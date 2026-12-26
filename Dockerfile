FROM ubuntu:26.04 AS etimage

#update ubuntu os
RUN apt update
RUN apt upgrade -y

#install required packages
RUN apt install -y openssl sudo openssh-client curl dos2unix gettext-base netcat-openbsd unzip tzdata postgresql-client vim

#Create docker directory and copy environment variables.
WORKDIR /opt/docker
COPY ./.env webapp.env
RUN dos2unix webapp.env
RUN chmod 740 webapp.env

#create docker group
RUN export DOCKER_GID=$(cat /opt/docker/webapp.env | grep DOCKER_GID | awk -F "=" '{print $2}') && \
    groupadd --gid $DOCKER_GID docker

#Import certficates
RUN sudo install -d -g docker -m 0750 certs
COPY ./docker/private/*.crt certs
RUN chmod 744 certs/*.crt
COPY ./docker/private/*.key certs
RUN chmod 700 certs/*.key



################################
## MY JAVA IMAGE
###############################
FROM etimage AS etjava

## Create directories
ARG WEBAPP_HOME=/app
ENV WEBAPP_HOME=${WEBAPP_HOME}
#RUN sudo install -d -o webappuser -g docker -m 0750 $WEBAPP_HOME

#Create java user and assign java user to docker group
RUN useradd -g docker -c "Java user" --shell /bin/bash --create-home --home-dir /opt/myjava javauser
RUN useradd -g docker -c "Webapp application user" --shell /bin/bash --create-home --home-dir $WEBAPP_HOME webappuser

RUN sudo install -d -o webappuser -g docker -m 0750 $WEBAPP_HOME/bin
RUN sudo install -d -o webappuser -g docker -m 0750 $WEBAPP_HOME/src
RUN sudo install -d -o webappuser -g docker -m 0750 $WEBAPP_HOME/target
RUN sudo install -d -o webappuser -g docker -m 0750 $WEBAPP_HOME/API
RUN sudo install -d -o webappuser -g docker -m 0750 $WEBAPP_HOME/etc
RUN sudo install -d -o webappuser -g docker -m 0750 $WEBAPP_HOME/lib

#create directory and set permissions
WORKDIR /opt/myjava

##INSTALL jdk
ARG ARCHITECTURE=amd64
ARG JAVA_VERSION=25.0.5.1

RUN --mount=type=bind,source=docker/Software,target=/tmp/sw \
  set -eux; \
  case "$ARCHITECTURE" in \
    amd64) JDK_TAR=jdk-"$JAVA_VERSION"_linux-x64_bin.tar.gz ;; \
    arm64) JDK_TAR=jdk-"$JAVA_VERSION"_linux-aarch64_bin.tar.gz ;; \
    *) echo "Unsupported architecture: $ARCHITECTURE" >&2; exit 1 ;; \
  esac; \
  tar -xzf "/tmp/sw/$JDK_TAR" -C /opt/myjava
ENV JAVA_HOME="/opt/myjava/jdk-$JAVA_VERSION"

##INSTALL maven
COPY ./docker/Software/apache-maven-3.10.3-bin.tar.gz /opt/myjava/
RUN tar -xzvf apache-maven-3.10.3-bin.tar.gz
RUN rm apache-maven-3.10.3-bin.tar.gz
ENV M2_HOME=/opt/myjava/apache-maven-3.10.3

##SET Java environment variables
ENV PATH="$JAVA_HOME/bin:$M2_HOME/bin:$WEBAPP_HOME/bin:$PATH"

#import self signed certificates in java
RUN keytool -import -trustcacerts -keystore "$JAVA_HOME/lib/security/cacerts" -storepass changeit -noprompt -alias keycloak -file /opt/docker/certs/kc.crt
RUN keytool -import -trustcacerts -keystore "$JAVA_HOME/lib/security/cacerts" -storepass changeit -noprompt -alias webapp -file /opt/docker/certs/webapp.crt

## INSTALL ENCRYPTOR
##Copy scripts
COPY --chmod=0750 --chown=webapp:docker ./docker/scripts/webapp/. $WEBAPP_HOME/bin/.

##Compile library to have access to encyptor
RUN --mount=type=bind,source=library,target=$WEBAPP_HOME/src/library \
    runuser -u webappuser -- \
    mvn clean install -f $WEBAPP_HOME/src/library/pom.xml \
    -Dmaven.repo.local=$WEBAPP_HOME/.m2/repository \
    -Pcontainer -Dcontainer.target.dir=$WEBAPP_HOME/target/library

##CREATE OPERATING SYSTEM USERS
WORKDIR /opt/docker

#copy private files
COPY ./docker/private/encrypt-key.txt ./
COPY ./docker/private/encrypt-salt.txt ./

#Create administrator user
RUN export APP_USER_ADMIN_ENC_PASSWORD=$(cat /opt/docker/webapp.env | grep APP_USER_ADMIN_ENC_PASSWORD | awk -F "=" '{print $2}') && \
    ADMUSER_PASS=$(encrypt.sh -k "$(cat encrypt-key.txt)" -s "$(cat encrypt-salt.txt)" "$APP_USER_ADMIN_ENC_PASSWORD") && \
    ADMUSER_CYPHERED_PASSWORD=$(openssl passwd -1 "$ADMUSER_PASS") && \
    useradd -c "Administrator user" --password "$ADMUSER_CYPHERED_PASSWORD" --shell /bin/bash --create-home --home-dir /home/admuser admuser
RUN usermod -a -G sudo admuser

#Create a simple user
RUN export APP_USER_TEST_ENC_PASSWORD=$(cat /opt/docker/webapp.env | grep APP_USER_TEST_ENC_PASSWORD | awk -F "=" '{print $2}') && \
    SAMSEPI0L_PASS=$(encrypt.sh -k "$(cat encrypt-key.txt)" -s "$(cat encrypt-salt.txt)" "$APP_USER_TEST_ENC_PASSWORD") && \
    SAMSEPI0L_CYPHERED_PASSWORD=$(openssl passwd -1 "$SAMSEPI0L_PASS") && \
    useradd -c "Simple user." --password "$SAMSEPI0L_CYPHERED_PASSWORD" --shell /bin/bash --create-home --home-dir /home/samsepi0l samsepi0l

#remove sesitive files from image
RUN rm encrypt-key.txt
RUN rm encrypt-salt.txt

################################
## MY POSTGRESQL IMAGE
###############################
FROM etjava AS postgreset

ENV DEBIAN_FRONTEND=noninteractive

#Create postgres user
RUN export POSTGRES_GID=$(cat /opt/docker/webapp.env | grep POSTGRES_GID | awk -F "=" '{print $2}') && \
    groupadd --gid $POSTGRES_GID postgres

RUN export POSTGRES_UID=$(cat /opt/docker/webapp.env | grep POSTGRES_UID | awk -F "=" '{print $2}') && \
    useradd -u $POSTGRES_UID -g postgres -c "PostgreSQL Administrator" --shell /bin/bash --home-dir /opt/postgresql postgres

RUN usermod -a -G docker postgres

#create app directory
WORKDIR /opt/mypostgres

RUN chown postgres:postgres /opt/mypostgres
RUN sudo -u postgres mkdir -m 700 data
RUN sudo -u postgres mkdir -m 755 logs

#Install postgres
RUN apt install -y postgresql

#copy files, scripts, etc
COPY ./docker/scripts/database/. scripts/.
RUN chown postgres:postgres -R scripts/
RUN chmod 755 -R scripts/


################################
## MY NGINX IMAGE
###############################
FROM etimage AS etnginx

#install nginx
RUN apt install -y nginx

RUN useradd -g docker -c "Nginx application user" --shell /bin/bash --create-home --home-dir /opt/nginx nginx
WORKDIR /opt/nginx

#copy sites and enable them
COPY ./docker/scripts/nginx .
RUN find ./ -type f -name "*.sh" | xargs chmod +x
RUN find ./ -maxdepth 1 -type f -name "*.sh" | xargs dos2unix
RUN chmod 740 nginx.entrypoint.sh

############################################
## Keycloak
############################################
FROM etjava AS keycloaket

RUN useradd -g docker -c "Keycloak application user" --shell /bin/bash --create-home --home-dir /opt/keycloak keycloak

COPY ./docker/Software/keycloak-26.8.4.zip /opt/keycloak

WORKDIR /opt/keycloak
COPY ./docker/scripts/keycloak .
RUN find ./ -maxdepth 1 -type f -name "*.sh" | xargs dos2unix
RUN find ./ -maxdepth 1 -type f -name "*.sh" | xargs chmod +x

#copy certificates and keys
RUN chown keycloak:docker /opt/docker/certs/kc.unsecure.key

USER keycloak

RUN unzip keycloak-26.8.4.zip
RUN rm keycloak-26.8.4.zip

ENV HOME=/opt/keycloak
ENV PATH="$HOME/keycloak-26.8.4/bin:$PATH"

############################################
## MY webapp IMAGE
############################################
FROM etjava AS webapp

STOPSIGNAL SIGINT

COPY --chmod=0750 --chown=webappuser:docker ./API/. $WEBAPP_HOME/API/.
COPY --chmod=0750 --chown=webappuser:docker ./application.yml $WEBAPP_HOME/etc/.
COPY --chmod=0750 --chown=webappuser:docker ./docker/Software/junit-platform-console-standalone-6.1.3.jar $WEBAPP_HOME/lib/.

#Clone the application
RUN --mount=type=bind,source=model,target=$WEBAPP_HOME/src/model \
    runuser -u webappuser -- \
    $WEBAPP_HOME/bin/compile.sh model

RUN --mount=type=bind,source=utils,target=$WEBAPP_HOME/src/utils \
    runuser -u webappuser -- \
    $WEBAPP_HOME/bin/compile.sh utils

############################################
## USER SERVICE
############################################
FROM webapp AS user

RUN --mount=type=bind,source=userKc,target=$WEBAPP_HOME/src/userKc \
    runuser -u webappuser -- \
    $WEBAPP_HOME/bin/compile.sh userKc

############################################
## SCHEMA SERVICE
############################################
FROM webapp AS schema

RUN --mount=type=bind,source=schema,target=$WEBAPP_HOME/src/schema \
    runuser -u webappuser -- \
    $WEBAPP_HOME/bin/compile.sh schema

############################################
## MESSENGER SERVICE
############################################
FROM webapp AS messenger

RUN --mount=type=bind,source=messenger,target=$WEBAPP_HOME/src/messenger \
    runuser -u webappuser -- \
    $WEBAPP_HOME/bin/compile.sh messenger

############################################
## COMPANY SERVICE
############################################
FROM webapp AS company

RUN --mount=type=bind,source=company,target=$WEBAPP_HOME/src/company \
    runuser -u webappuser -- \
    $WEBAPP_HOME/bin/compile.sh company

############################################
## FRONTEND SERVICE
############################################
FROM webapp AS frontend

RUN --mount=type=bind,source=frontend,target=$WEBAPP_HOME/src/frontend \
    runuser -u webappuser -- \
    $WEBAPP_HOME/bin/compile.sh frontend

############################################
## CLAUDE
############################################

FROM webapp AS claude

RUN PASSWORD=$(openssl passwd -1 secret) && \
    useradd -c "User to run claude assistant" \
    -g docker \
    --password "$PASSWORD" \
    --shell /bin/bash \
    --create-home --home-dir /home/claudia \
    claudia

RUN chmod -R g+rwX $WEBAPP_HOME/.m2 && \
    find $WEBAPP_HOME/.m2 -type d -exec chmod g+s {} +
RUN chmod -R g+w $WEBAPP_HOME/target
RUN chmod -R g+w $WEBAPP_HOME/lib

WORKDIR /home/claudia

RUN runuser -u claudia -- curl -fsSL -O https://claude.ai/install.sh
RUN chmod +x install.sh
RUN runuser -u claudia -- ./install.sh
RUN rm install.sh

ENV CLAUDIA_HOME=/home/claudia
ENV CLAUDE_CONFIG_DIR=$CLAUDIA_HOME/.claude
ENV PATH="$CLAUDIA_HOME/.local/bin:$PATH"