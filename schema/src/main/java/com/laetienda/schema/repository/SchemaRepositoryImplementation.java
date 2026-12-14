package com.laetienda.schema.repository;

import tools.jackson.databind.ObjectMapper;
import com.laetienda.lib.exception.NotValidCustomException;
import com.laetienda.model.schema.DbItem;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.HttpStatusCodeException;

import java.util.List;
import java.util.Map;

@Repository
public class SchemaRepositoryImplementation implements SchemaRepository{
    private final static Logger log = LoggerFactory.getLogger(SchemaRepositoryImplementation.class);

    @Autowired private ObjectMapper jsonMapper;
    @Autowired private ItemRepository repo;

    @PersistenceContext
    private EntityManager em;

    @Override
    @Transactional
    public <T> T create(Class<T> clazz, DbItem item) throws HttpStatusCodeException {
        log.debug("SCHEMA_REPO::create $clazzName: {}", clazz.getName());
        try{
            em.persist(item);
            return clazz.cast(item);
        }catch(Exception ex){
            log.error("SCHEMA_REPOSITORY::create. {}", ex.getMessage());
            log.trace("SCHEMA_REPOSITORY::create. {}", ex.getMessage(), ex);
            throw new HttpClientErrorException(HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage());
        }
    }

    @Override
    @Transactional
    public <T> T update(Class<T> clazz, DbItem item) throws NotValidCustomException {
        log.debug("SCHEMA_REPO::update $clazzName: {}", clazz.getName());

        try {
            T temp = clazz.cast(item);
            temp = em.merge(temp);
            em.persist(temp);
            return temp;
        }catch(DataAccessException de){
            log.warn("SCHEMA_REPOSITORY::update. {}", de.getMessage());
            log.debug("SCHEMA_REPOSITORY::update. {}", de.getMessage(), de);
            throw new HttpClientErrorException(HttpStatus.INTERNAL_SERVER_ERROR, de.getMessage());
        }catch(ClassCastException e){
            log.warn("SCHEMA_REPOSITORY::update.. {}", e.getMessage());
            throw new HttpClientErrorException(HttpStatus.BAD_REQUEST, e.getMessage());
        }catch(Exception e){
            log.warn("SCHEMA_REPOSITORY::update... {}", e.getMessage());
            throw new HttpClientErrorException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    @Override
    public <T> T find(Class<T> clazz, Map<String, String> body) {
        log.debug("SCHEMA_REPO::find $clazzName: {}", clazz.getName());
        Map.Entry<String, String> entry = body.entrySet().stream().findFirst().get();
        String key = entry.getKey();
        String value = entry.getValue();

        String query = String.format("SELECT t FROM %s t WHERE t.%s = :value", clazz.getName(), key);
        log.debug("SCHEMA_REPO::find $query: {}", query);
        TypedQuery<T> jpaQuery = em.createQuery(query, clazz);
        jpaQuery.setParameter("value", value);

        try{
            return jpaQuery.getSingleResult();
        }catch(NoResultException ex){
            return null;
        }
    }

    @Override
    public List<? extends DbItem> findAll(
            Class<? extends DbItem> clazz,
            Map<String, String> params,
            String currentUserId
    ) throws HttpServerErrorException {
        log.debug("SCHEMA_REPO::findAll $clazzName: {}", clazz.getName());

        String query = getQuery(clazz, params, currentUserId);

        TypedQuery<? extends DbItem> jpaQuery = em.createQuery(query, clazz);
        return jpaQuery.getResultList();
    }

    private String getQuery(
            Class<? extends DbItem> clazz,
            Map<String, String> params,
            String currentUserId
    ){
        StringBuilder query = new StringBuilder(
                String.format("SELECT DISTINCT t FROM %s t ", clazz.getName())
        );
        query.append("LEFT JOIN t.readers r ");
        query.append("LEFT JOIN t.readerGroups rg ");
        query.append("LEFT JOIN rg.members rgm ");
        query.append("LEFT JOIN t.editors e ");
        query.append("LEFT JOIN t.editorGroups eg ");
        query.append("LEFT JOIN eg.members egm ");
        query.append(
                "WHERE (rgm = '%s' OR r = '%s' OR egm = '%s' OR e = '%s' OR t.owner = '%s') "
                        .replace("%s", currentUserId)
        );

        if(params.containsKey("owner")){
            String value = params.get("owner");
            query.append("AND (t.owner = '{userId}') "
                    .replace("{userId}", value.isEmpty() ? currentUserId : value));
        }

        if(params.containsKey("editor")){
            String value = params.get("editor");
            query.append(
                    "AND (t.owner = '{uid}' OR e = '{uid}' OR egm = '{uid}') "
                    .replace("{uid}", value.isEmpty() ? currentUserId : value)
            );
        }

        if(params.containsKey("reader")){
            String value = params.get("reader");
            query.append(
                    "AND (t.owner = '{uid}' OR e = '{uid}' OR egm = '{uid}' OR r = '{uid}' OR rgm = '{uid}') "
                    .replace("{uid}", value.isEmpty() ? currentUserId : value)
            );
        }

        return query.toString();
    }

    @Override
    public <T> List<T> findByQuery(Class<T> clazz, Map<String, String> body) throws NotValidCustomException {
        log.debug("SCHEMA_REPO::findByQuery. $clazz: {} | $query: {}", clazz.getName(), body.get("query"));

        TypedQuery<T> jpaQuery = em.createQuery(body.get("query"), clazz);
        return jpaQuery.getResultList();
    }

    @Override
    @Transactional
    public <T> void delete(Class<T> clazz, T item) throws HttpStatusCodeException {
        log.debug("SCHEMA_REPO::delete $clazzName: {}", clazz.getName());
        em.remove(item);
    }

    @Override
    public <T> T findById(Long id, Class<T> clazz) throws HttpStatusCodeException {
        log.debug("SCHEMA_REPO::findById $clazz: {}", clazz.getName());
        String query = String.format("SELECT t FROM %s t WHERE t.id = :id", clazz.getName());
        log.debug("SCHEMA_REPO::findById. $id: {}, $query: {}", id, query);

        TypedQuery<T> jpaQuery = em.createQuery(query, clazz);
        jpaQuery.setParameter("id", id);

        try {
            return jpaQuery.getSingleResult();
        }catch(NoResultException ex){
            log.debug("SCHEMA_REPO::findById. $error: {}", ex.getMessage());
            return null;
        }
    }

    @Transactional
    public boolean deleteUserById(String userId){
        log.debug("SCHEMA_REPO::deleteUserById. $userId: {}", userId);

        List<DbItem> readers =  repo.findByEditors(userId);
        readers.stream()
                .peek(item -> item.removeEditor(userId))
                .forEach(item -> em.merge(item));

        List<DbItem> editors = repo.findByReaders(userId);
        editors.stream()
                .peek(item -> item.removeReader(userId))
                .forEach(item -> em.merge(item));

        return true;
    }
}
