# IntelliJ IDEA
## Run Junit test
```bash
-Djasypt.encryptor.password=secret -Dspring.config.additional-location=C:\Users\username\DevSpace\webapp\API\,C:\Users\username\DevSpace\webapp\
```
## Shortcuts

+ Abbreviation: ```sapi```
+ Description: ```Api description in API\application.yml```
+ Applicable: ```Other```
```yml
# METHOD: $METHOD$ | BODY: $BODY_DESCRIPTION$ | CODE: $CODE$ | RESP: $RESP$
```
+ Abbreviation: ```sapilong```
+ Description: ```Api description in API\application.yml```
+ Applicable: ```Other```
```yaml
# ACTION: $ACTION_DESCRIPTION$
# METHOD: $METHOD$
# PATH VARIABLES:
# - $PATH_VARIABLE_1$: $PATH_VARIABLE_DESCRIPTION_1$
# - $PATH_VARIABLE_2$: $PATH_VARIABLE_DESCRIPTION_2$ 
# QUERY PARAMETERS:
# - $PARAMETER$: $PARAMETER_DESCRIPTION$
# REQUEST BODY: $BODY_DESCRIPTION$
# ON SUCCESS:
# - Code: $CODE$
# - Body: $RETURN_BODY$
# ERRORS:
# - 400: $ERROR_400_DESCRIPTION$ 
# - 401: $ERROR_401_DESCRIPTION$
# - 403: $ERROR_403_DESCRIPTION$
# - 404: $ERROR_404_DESCRIPTION$
# - 500: $ERROR_500_DESCRIPTION$
```

+ Abbreviation: ```slog```
+ Description: ```insert log```
+ Applicable: ```Java -> Statement```
```java
log.$LEVERL$("$TIER$_$CLASS$::$method$ | $mess$");
```

+ Abbreviation: ```slogd```
+ Description: ```insert debug log```
+ Applicable: ```Java -> Statement```
```java
log.debug("$TIER$_$CLASS$::$method$ | $mess$");
```

+ Abbreviation: ```smvc```
+ Description: ```create mvc to test end point```
+ Applicable: ```Java -> Statement```
```java
mvc.perform($METHOD$($ADDRESS$)
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString($OBJECT$))
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + $USER_TOKEN$))
        .andExpect(status().$EXPECTED$())
```

+ Abbreviation: ```stest```
+ Description: ```It works for create task of pending implementation```
+ Applicable: ```Java -> Declaration```
```java
@Test
public void $NAME_OF_TEST$() throws Exception {
    fail();
}
```

+ Abbreviation: ```svalue```
+ Description: ```Add spring boot value shortcut```
+ Applicable: ```Java -> Declaration```
```java
@Value("${$VALUE$}")
private String
```


# BUILD
## Build libraries

**Library - development**
```bash
mvn clean install -f library/pom.xml \
-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository \
-Daether.installer.hardLink=false
```

**Model - development**
```bash
mvn clean install -f model/pom.xml \
-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository \
-Daether.installer.hardLink=false
```

**Utils- development**
```bash
mvn clean install -f utils/pom.xml \
-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository \
-Daether.installer.hardLink=false
```

**Schema - development**
```bash
mvn clean install -f schema/pom.xml \
-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository \
-Dencrypt.key="$(cat /run/secrets/encrypt-key)" \
-Dencrypt.salt="$(cat /run/secrets/encrypt-salt)" \
-Dspring.config.additional-location=$(pwd)/API/,$(pwd)/ \
-Daether.installer.hardLink=false
```

## Build - User Module
```bash
mvn clean install -f userKc/pom.xml \
-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository \
-Dencrypt.key="$(cat /run/secrets/encrypt-key)" \
-Dencrypt.salt="$(cat /run/secrets/encrypt-salt)" \
-Dspring.config.additional-location=$(pwd)/API/,$(pwd)/
```

# TEST

## Test - User Module

### Test - User Module - Development

**Test all - dev**
```bash
( set -a; . <(tr -d '\r' < .env | grep -E '^[A-Za-z_][A-Za-z0-9_]*='); set +a
mvn clean test -f "$WEBAPP_HOME/src/userKc/pom.xml" \
"-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository" \
"-Dencrypt.key=$(cat /run/secrets/encrypt-key)" \
"-Dencrypt.salt=$(cat /run/secrets/encrypt-salt)" \
"-Dspring.config.additional-location=$WEBAPP_HOME/API/,$WEBAPP_HOME/etc/" )
```
**Test User specific method - dev**
```bash
( set -a; . <(tr -d '\r' < .env | grep -E '^[A-Za-z_][A-Za-z0-9_]*='); set +a
mvn clean test -f userKc/pom.xml -Dtest='UserTest#find' \
-Dmaven.repo.local=/opt/myjava/.m2/repository \
-Dencrypt.key="$(cat /run/secrets/encrypt-key)" \
-Dencrypt.salt="$(cat /run/secrets/encrypt-salt)" \
-Dspring.config.additional-location=$(pwd)/API/,$(pwd)/ )
```

### Test - User Module - Production
```bash
java -cp "$WEBAPP_HOME/lib/junit-platform-console-standalone-6.0.3.jar:$DIR/classes:$DIR/test-classes:$WEBAPP_HOME/lib/*" \
  "-Dencrypt.key=$ENCRYPT_KEY" \
  "-Dencrypt.salt=$ENCRYPT_SALT" \
  "-Dspring.config.additional-location=$WEBAPP_HOME/API/,$WEBAPP_HOME/etc/" \
  org.junit.platform.console.ConsoleLauncher execute \
  --scan-classpath
```

## Test - Schema module

**Schema - test all**
```bash
mvn clean test -f schema/pom.xml \
"-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository" \
"-Dencrypt.key=$(cat /run/secrets/encrypt-key)" \
"-Dencrypt.salt=$(cat /run/secrets/encrypt-salt)" \
"-Dspring.config.additional-location=$WEBAPP_HOME/API/,$WEBAPP_HOME/etc/"
```

## Test - Messenger module

**Messenger - test all**
```bash
mvn clean test -f messenger/pom.xml \
"-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository" \
"-Dencrypt.key=$(cat /run/secrets/encrypt-key)" \
"-Dencrypt.salt=$(cat /run/secrets/encrypt-salt)" \
"-Dspring.config.additional-location=$WEBAPP_HOME/API/,$WEBAPP_HOME/etc/"
```

## Test - Company module

**Company - test all**
```bash
mvn clean test -f company/pom.xml \
"-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository" \
"-Dencrypt.key=$(cat /run/secrets/encrypt-key)" \
"-Dencrypt.salt=$(cat /run/secrets/encrypt-salt)" \
"-Dspring.config.additional-location=$WEBAPP_HOME/API/,$WEBAPP_HOME/etc/"
```

## Test - Frontend

**Frontend - Test All**
```bash
mvn clean test -f frontend/pom.xml \
"-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository" \
"-Dencrypt.key=$(cat /run/secrets/encrypt-key)" \
"-Dencrypt.salt=$(cat /run/secrets/encrypt-salt)" \
"-Dspring.config.additional-location=$WEBAPP_HOME/API/,$WEBAPP_HOME/etc/"
```

**Frontend - Test single method**
```bash
mvn clean test -f frontend/pom.xml -Dtest='FrontendCompanyTest#getAllCompanyLayout' \
-Dmaven.repo.local=$WEBAPP_HOME/.m2/repository \
-Dencrypt.key="$(cat /run/secrets/encrypt-key)" \
-Dencrypt.salt="$(cat /run/secrets/encrypt-salt)" \
-Dspring.config.additional-location=$(pwd)/API/,$(pwd)/
```

# RUNNING
## User module
```bash
java -ea -Dencrypt.key=$(cat /run/secrets/encrypt-key) \
-Dencrypt.salt=$(cat /run/secrets/encrypt-salt) \
-Dspring.config.additional-location=$(pwd)/API/,$(pwd)/ \
-jar /opt/myjava/.m2/repository/com/laetienda/userKc/1.0-SNAPSHOT/userKc-1.0-SNAPSHOT.jar
```

# DEPRECATED

## Encrypt passwords
### Encrypt by using jasypt bin script
```bash
#ENCRYPT
/opt/jasypt/jasypt-1.9.3/bin/encrypt.sh algorithm="PBEWITHHMACSHA512ANDAES_256" saltGeneratorClassName="org.jasypt.salt.RandomSaltGenerator" ivGeneratorClassName="org.jasypt.iv.RandomIvGenerator" \
password="password" input="plainsecretpassword"
    
#DECRYPT
/opt/jasypt/jasypt-1.9.3/bin/decrypt.sh algorithm="PBEWITHHMACSHA512ANDAES_256" saltGeneratorClassName="org.jasypt.salt.RandomSaltGenerator" ivGeneratorClassName="org.jasypt.iv.RandomIvGenerator" \
password="password" input="encryptedsecretpassword"
```

### Encrypt by using maven plugin
```bash
#ENCRYPT
mvn jasypt:encrypt-value -Djasypt.encryptor.password="password" -Djasypt.plugin.value="DEC(plain)" -f pom.xml
    
#DECRYPT
mvn jasypt:decrypt-value -Djasypt.encryptor.password="password" -Djasypt.plugin.value="ENC(encrypted)" -f pom.xml
```