package com.laetienda.schema;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.laetienda.lib.options.DbUserAccessPolicy;
import com.laetienda.lib.options.DbServiceAccessPolicy;
import com.laetienda.model.schema.DbGroup;
import com.laetienda.model.schema.ItemTypeA;
import com.laetienda.model.user.TestUserDto;
import com.laetienda.utils.lib.UtilsBox;
import com.laetienda.utils.service.api.ApiUser;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SchemaTestConfiguration.class)
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class DbGroupTest {
    private static TestUserDto[] USERS;

    private final String clazzName = Base64.getUrlEncoder().encodeToString(ItemTypeA.class.getName().getBytes(StandardCharsets.UTF_8));

    private ItemTypeA[] items;
    private DbGroup[] groups;

    @Autowired private Environment env;
	@Autowired private MockMvc mvc;
	@Autowired private ObjectMapper json;
    @Autowired private ApiUser apiUser;
    @Autowired private RestClient client;
    @Autowired private OAuth2AuthorizedClientManager authorizedClientManager;

    @Value("${api.schema.create.uri}")
    private String createUri;

    @Value("${api.schema.find.uri}")
    private String findTestItemUri;

    @Value("${api.schema.findById.uri}")
    private String findItemByIdUri;

    @Value("${api.schema.update.uri}")
    private String updateTestItemUri;

    @Value("${api.schema.deleteUserById.uri}")
    private String deleteUserByIdUri;

    @Value("${api.schema.group.uri.findByName}")
    private String findGroupByNameUri;

    @Value("${api.schema.group.uri.delete}")
    private String deleteGroupUri;

    @Value("${api.schema.group.uri.update}")
    private String updateGroupUri;

    @Value("${api.schema.group.uri.member.add}")
    private String addGroupMemberUri;

    @Value("${api.schema.group.uri.member.remove}")
    private String removeGroupMemberUri;

    @Value("${api.schema.group.uri.findAll}")
    private String findAllGroupUri;

    @Value("${api.schema.findAll.uri}")
    private String findAllItemsUri;

    private void build(int numberOfEntries, String name){

        groups = new DbGroup[numberOfEntries +1];
        items = new ItemTypeA[numberOfEntries +1];

        for(int g = 1; g < groups.length; g++){
            groups[g] = new DbGroup(String.format("testGroup_%d_%s", g, name));
            groups[g].setServiceAccessPolicy(DbServiceAccessPolicy.NO_SERVICE);
        }

        for(int i=1; i < items.length; i++){
            items[i] = new ItemTypeA(
                    String.format("testItemGroup_%d_%s", i, name), 18+i,
                    String.format("1453 Villeray. Apto %d", i));
        }
    }

    @Test
    void cycle() throws Exception {
        build(2, "cycle");
        groups[1] = createFirstGroup();
        groups[2] = createSecondGroup();
        deleteEntries();
    }

    private DbGroup createFirstGroup() throws Exception {
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        items[1].addReaderGroup(groups[1]);

        //SUCCESSFUL: Create group
        MvcResult response = mvc.perform(post(createUri, clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isOk()).andReturn();
        items[1] = json.readValue(response.getResponse().getContentAsString(), ItemTypeA.class);
        assertNotNull(items[1]);
        assertNotNull(items[1].getId());

        getItem(items[1].getUsername(), USERS[1].getToken());

        //Find group by name
        response = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        DbGroup result = json.readValue(response.getResponse().getContentAsString(), DbGroup.class);
        assertNotNull(result);
        assertNotNull(result.getId());
        assertEquals(groups[1].getName(), result.getName());
        assertEquals(result.getOwner(), USERS[1].getUserId());

        return result;
    }

    private DbGroup createSecondGroup() throws Exception {
        groups[2].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);

        items[2].addReaderGroup(groups[2]);
        items[2].addReaderGroup(groups[1]);

        //Create second group
        MvcResult response = mvc.perform(post(createUri, clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[2])))
                .andExpect(status().isOk()).andReturn();
        items[2] = json.readValue(response.getResponse().getContentAsString(), ItemTypeA.class);

        //Find group by name
        response = mvc.perform(get(findGroupByNameUri, groups[2].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        DbGroup result = json.readValue(response.getResponse().getContentAsString(), DbGroup.class);
        assertNotNull(result);
        assertNotNull(result.getId());
        assertEquals(groups[2].getName(), result.getName());
        assertEquals(result.getOwner(), USERS[2].getUserId());

        getItem(items[2].getUsername(), USERS[1].getToken());

        return result;
    }

    private void deleteEntries() throws Exception {

        for(int i=1; i < groups.length; i++){

            if(groups[i].getId() == null) {
                MvcResult resp = mvc.perform(get(findGroupByNameUri, groups[i].getName())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[i].getToken()))
                        .andExpect(status().isOk()).andReturn();
                groups[i] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);
            }

            mvc.perform(get(findGroupByNameUri, groups[i].getName())
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[i].getToken())
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());

            mvc.perform(MockMvcRequestBuilders.delete(deleteGroupUri, groups[i].getId())
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[i].getToken()))
                    .andExpect(status().isNoContent());

            mvc.perform(get(findGroupByNameUri, groups[i].getName())
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[i].getToken())
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound());
        }

        for(int i=1; i < items.length; i++){
            deleteItem(i);
        }
    }

    private void deleteItem(int id) throws Exception {
        String deleteItemUri = env.getProperty("api.schema.deleteById.uri");
        assertNotNull(deleteItemUri);

        Map<String, String> body = Map.of("username", items[id].getUsername());

        mvc.perform(post(findTestItemUri, clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[id].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk());

        mvc.perform(delete(deleteItemUri, items[id].getId(), clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[id].getToken()))
                .andExpect(status().isNoContent());

        mvc.perform(post(findTestItemUri, clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[id].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isNotFound());
    }

    @Test
    void createGroupWithoutPolicy() throws Exception {
        build(1, "createGroupWithoutPolicy");
        groups[1].setName("testDbGroup_createGroupWithoutPolicy");
        items[1].addReaderGroup(groups[1]);

        //BAD_REQUEST: Create group without policy
        mvc.perform(post(createUri,clazzName)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(items[1])))
        .andExpect(status().isBadRequest());
    }

    @Test
    void createWithWrongUserIdList() throws Exception {
        build(1, "createWithWrongUserIdList");

        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL).addMember(USERS[0].getUserId());
        items[1].addReaderGroup(groups[1]);

        mvc.perform(post(createUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isBadRequest());

        groups[1].removeMember(USERS[0].getUserId());
        groups[1].addMember("not-valid-user-id");

        mvc.perform(post(createUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createGroupWithServiceAccount() throws Exception {
        build(1,  "createGroupWithServiceAccount");

        mvc.perform(post(createUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[0].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createGroupWithOwner() throws Exception{
        build(1,  "createGroupWithOwner");

        items[1].setOwner(USERS[1].getUserId());
        groups[1].setOwner(USERS[1].getUserId());
        items[1].addReaderGroup(groups[1]);

        mvc.perform(post(createUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createGroupWithRepeatedName() throws Exception {
        String address = env.getProperty("api.schema.group.uri.orphans");
        assertNotNull(address);

        build(2, "createGroupWithRepeatedName");

        groups[1].setName("testDbGroup_createGroupWithRepeatedName").setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        groups[2].setName("testDbGroup_createGroupWithRepeatedName").setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        items[1].addReaderGroup(groups[1]);
        items[1].addEditorGroup(groups[2]);

        mvc.perform(post(createUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isBadRequest());

        MvcResult resp = mvc.perform(get(address)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        List<DbGroup> orphans = json.readValue(resp.getResponse().getContentAsString(), new TypeReference<List<DbGroup>>(){});
        assertNotNull(orphans);
        assertTrue(orphans.size() == 1);
        assertTrue(orphans.getFirst().getName().equals(groups[1].getName()));

        Map<String, String> body = Map.of("username", items[1].getUsername());
        mvc.perform(post(findTestItemUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isNotFound());

        mvc.perform(delete(deleteGroupUri, orphans.getFirst().getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken()))
                .andExpect(status().isNoContent());
    }

    @Test
    void findAllGroups() throws Exception {
        build(3, "findAllGroups");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        groups[2].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        groups[2].addMember(USERS[1].getUserId());
        groups[3].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        groups[3].addMember(USERS[1].getUserId());
        groups[3].addMember(USERS[2].getUserId());

        items[1].addEditorGroup(groups[1]);
        items[1].addReaderGroup(groups[2]);
        items[1].addReaderGroup(groups[3]);

        items[1] = createTestItem(1);
        assertEquals(2, items[1].getReaderGroups().size());
        assertEquals(1, items[1].getEditorGroups().size());

        groups[1] = items[1].getEditorGroups().stream()
                .filter(g -> g.getName().equals(groups[1].getName()))
                .findFirst().orElse(null);
        groups[2] = items[1].getReaderGroups().stream()
                .filter(g -> g.getName().equals(groups[2].getName()))
                .findFirst().orElse(null);
        groups[3] = items[1].getReaderGroups().stream()
                .filter(g -> g.getName().equals(groups[3].getName()))
                .findFirst().orElse(null);

        MvcResult resp = mvc.perform(get(findAllGroupUri)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                                .accept(MediaType.APPLICATION_JSON))
                        .andExpect(status().isOk()).andReturn();
        List<DbGroup> results = json.readValue(resp.getResponse().getContentAsString(), new TypeReference<List<DbGroup>>() {});

        assertEquals(3, results.size());
        assertTrue(results.stream().anyMatch(g -> g.getName().equals(groups[1].getName())));
        assertTrue(results.stream().anyMatch(g -> g.getName().equals(groups[2].getName())));
        assertTrue(results.stream().anyMatch(g -> g.getName().equals(groups[3].getName())));

        resp = mvc.perform(get(findAllGroupUri)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        results = json.readValue(resp.getResponse().getContentAsString(), new TypeReference<List<DbGroup>>() {});

        assertEquals(1, results.size());
        assertFalse(results.stream().anyMatch(g -> g.getName().equals(groups[1].getName())));
        assertFalse(results.stream().anyMatch(g -> g.getName().equals(groups[2].getName())));
        assertTrue(results.stream().anyMatch(g -> g.getName().equals(groups[3].getName())));

        resp = mvc.perform(get(findAllGroupUri)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[3].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        results = json.readValue(resp.getResponse().getContentAsString(), new TypeReference<List<DbGroup>>() {});

        assertEquals(0, results.size());
        assertFalse(results.stream().anyMatch(g -> g.getName().equals(groups[1].getName())));
        assertFalse(results.stream().anyMatch(g -> g.getName().equals(groups[2].getName())));
        assertFalse(results.stream().anyMatch(g -> g.getName().equals(groups[3].getName())));

        deleteItem(1);

        for(int c = 1; c <=3 ; c++) {
            mvc.perform(delete(deleteGroupUri, groups[c].getId())
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken()))
                    .andExpect(status().isNoContent());
        }
    }

    @Test
    void findAllItems() throws Exception {
        build(3, "findAllItems");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        groups[1].addMember(USERS[2].getUserId());

        items[1].addReaderGroup(groups[1]);
        items[2].addEditor(USERS[2].getUserId());
        items[2].addReader(USERS[1].getUserId());
        items[3].addReader(USERS[1].getUserId());

        items[1] = createTestItem(1);
        items[2] = createTestItem(2);
        items[3] = createTestItem(3);

        MvcResult resp = mvc.perform(get(findAllItemsUri, clazzName)
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken()))
                .andExpect(status().isOk()).andReturn();
        List<ItemTypeA> results = json.readValue(resp.getResponse().getContentAsString(), new  TypeReference<List<ItemTypeA>>() {});

        assertEquals(3, results.size());

        resp = mvc.perform(get(findAllItemsUri, clazzName)
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken()))
                .andExpect(status().isOk()).andReturn();
        results = json.readValue(resp.getResponse().getContentAsString(), new  TypeReference<List<ItemTypeA>>() {});

        assertEquals(2, results.size());

        resp = mvc.perform(get(findAllItemsUri, clazzName)
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[3].getToken()))
                .andExpect(status().isOk()).andReturn();
        results = json.readValue(resp.getResponse().getContentAsString(), new  TypeReference<List<ItemTypeA>>() {});

        assertEquals(1, results.size());

        deleteItem(1);
        deleteItem(2);
        deleteItem(3);

        groups[1] = items[1].getReaderGroups().stream()
                        .filter(g -> g.getName().equals(groups[1].getName()))
                        .findFirst().orElse(null);

        mvc.perform(delete(deleteGroupUri, groups[1].getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken()))
                        .andExpect(status().isNoContent());
    }

    @Test
    void updateItemAfterAddingNewGroup() throws Exception {
        build(1, "updateItemAfterAddingGroup");

        MvcResult resp = mvc.perform(post(createUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isOk()).andReturn();
        items[1] = json.readValue(resp.getResponse().getContentAsString(), ItemTypeA.class);
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        items[1].addReaderGroup(groups[1]);

        mvc.perform(put(updateTestItemUri, clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(items[1])))
                .andExpect(status().isBadRequest());

        deleteItem(1);
    }

    @Test
    void updateItemAfterAddingExistingGroup() throws Exception {
        build(2, "updateItemAfterAddingExistingGroup");

        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        items[1].addEditorGroup(groups[1]);

        groups[2].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        items[2].addEditorGroup(groups[2]);

        MvcResult resp = mvc.perform(post(createUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isOk()).andReturn();
        items[1] = json.readValue(resp.getResponse().getContentAsString(), ItemTypeA.class);

        resp = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken()))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        resp = mvc.perform(post(createUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[2])))
                .andExpect(status().isOk()).andReturn();
        items[2] = json.readValue(resp.getResponse().getContentAsString(), ItemTypeA.class);

        items[2].addEditorGroup(groups[1]);

        mvc.perform(put(updateTestItemUri, clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[2])))
                .andExpect(status().isBadRequest());

        deleteEntries();
    }

    @Test
    void deleteGroupUnauthorized() throws Exception {
        build(1, "deleteGroupUnauthorized");

        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        items[1].addEditorGroup(groups[1]);

        MvcResult resp = mvc.perform(post(createUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isOk()).andReturn();
        items[1] = json.readValue(resp.getResponse().getContentAsString(), ItemTypeA.class);

        mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        resp = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken()))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        mvc.perform(delete(deleteGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken()))
                .andExpect(status().isUnauthorized());

        deleteEntries();
    }

    @Test
    void updateGroupName() throws Exception{
        build(1, "updateGroupName");
        String name = "testGroup_updatedName";

        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        items[1].addEditorGroup(groups[1]);

        Map<String, String> body = Map.of("name", name);

        MvcResult resp = mvc.perform(post(createUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isOk()).andReturn();
        items[1] = json.readValue(resp.getResponse().getContentAsString(), ItemTypeA.class);

        resp = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        resp = mvc.perform(put(updateGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andReturn();

        mvc.perform(get(findGroupByNameUri, groups[1].getName())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound());

        resp = mvc.perform(get(findGroupByNameUri, name)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        deleteEntries();
    }

    @Test
    void updateGroupOwner() throws Exception{
        build(1, "updateOwner");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        items[1].addEditorGroup(groups[1]);
        items[1] = createTestItem(1);

        MvcResult resp = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        mvc.perform(put(addGroupMemberUri, groups[1].getId(), USERS[1].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        Map<String, String> body = Map.of("owner", USERS[2].getUserId());
        resp = mvc.perform(put(updateGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);
        assertEquals(groups[1].getOwner(), USERS[2].getUserId());

        mvc.perform(delete(removeGroupMemberUri, groups[1].getId(), USERS[1].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized()).andReturn();

        mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();

        mvc.perform(delete(deleteGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken()))
                .andExpect(status().isNoContent());

        deleteItem(1);
    }

    @Test
    void updateWithInvalidName() throws Exception{
        build(2,  "updateWithInvalidName");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        groups[2].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);

        items[1].addEditorGroup(groups[1]);
        items[2].addEditorGroup(groups[2]);
        items[1] = createTestItem(1);
        items[2] = createTestItem(2);

        MvcResult resp = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        Map<String, String> body = Map.of("name", groups[2].getName());

        mvc.perform(put(updateGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        deleteEntries();
    }

    @Test
    void updateGroupWithBadOwner() throws Exception{
        build(1, "updateGroupWithBadOwner");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        items[1].addEditorGroup(groups[1]);
        items[1] = createTestItem(1);

        MvcResult resp = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        mvc.perform(put(addGroupMemberUri, groups[1].getId(), USERS[1].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        Map<String, String> body = Map.of("owner", USERS[0].getUserId());

        mvc.perform(put(updateGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        deleteEntries();
    }

    @Test
    void updateGroupOwnerByNoOwner() throws Exception{
        build(1, "updateGroupOwnerByNoOwner");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        groups[1].addMember(USERS[2].getUserId());
        items[1].addEditorGroup(groups[1]);
        items[1] = createTestItem(1);

        groups[1] = items[1].getEditorGroups().stream()
                .filter(g -> g.getName().equals(groups[1].getName()))
                .findFirst().orElse(null);
        assertNotNull(groups[1]);

        Map<String, String> body = Map.of("owner", USERS[2].getUserId());
        mvc.perform(put(updateGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isUnauthorized());

        mvc.perform(put(updateGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isForbidden());

        mvc.perform(put(addGroupMemberUri, groups[1].getId(), USERS[1].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        MvcResult resp = mvc.perform(put(updateGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        assertTrue(groups[1].getMembers().contains(USERS[1].getUserId()));
        assertEquals(USERS[2].getUserId(), groups[1].getOwner());

        deleteEntries();
    }

    @Test
    void deleteUser()  throws Exception{
        build(1, "deleteUser");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        groups[1].addMember(USERS[2].getUserId());
        items[1].addEditorGroup(groups[1]);
        items[1] = createTestItem(1);

        groups[1] = items[1].getEditorGroups().stream()
                .filter(g -> g.getName().equals(groups[1].getName()))
                .findFirst().orElse(null);

        mvc.perform(delete(deleteUserByIdUri, USERS[2].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        mvc.perform(delete(removeGroupMemberUri, groups[1].getId(), USERS[2].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        mvc.perform(delete(deleteUserByIdUri, USERS[2].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNoContent());

        deleteEntries();
    }

    @Test
    void updateWithInvalidPolicy() throws Exception{
        build(1, "updateWithInvalidPolicy");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        items[1].addEditorGroup(groups[1]);
        items[1] = createTestItem(1);

        MvcResult resp = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        Map<String, String> body = Map.of("policy", "notValidPolicy");

        mvc.perform(put(updateGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        deleteEntries();
    }

    @Test
    void addReaderMember() throws Exception{
        build(1, "readerMember");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        items[1].addReaderGroup(groups[1]);
        items[1] = createTestItem(1);

        MvcResult resp = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        mvc.perform(get(findItemByIdUri, items[1].getId(), clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken()))
                .andExpect(status().isUnauthorized());

        resp = mvc.perform(put(addGroupMemberUri, groups[1].getId(), USERS[2].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        mvc.perform(get(findItemByIdUri, items[1].getId(), clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        deleteEntries();
    }

    @Test
    void addEditorMember() throws Exception{
        build(1, "editorMember");
        String newAddress = "17 Myself Street. Apt: 101";

        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        items[1].addEditorGroup(groups[1]);
        items[1] = createTestItem(1);

        items[1].setAddress(newAddress);

        mvc.perform(put(updateTestItemUri, clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isUnauthorized());

        groups[1] = items[1].getEditorGroups()
                .stream().filter(g -> g.getName().equals(groups[1].getName()))
                .findFirst().orElse(null);
        assertNotNull(groups[1]);

        mvc.perform(put(addGroupMemberUri, groups[1].getId(), USERS[2].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        MvcResult resp = mvc.perform(put(updateTestItemUri, clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isOk()).andReturn();
        items[1] = json.readValue(resp.getResponse().getContentAsString(), ItemTypeA.class);
        assertEquals(newAddress, items[1].getAddress());

        deleteEntries();

    }

    @Test
    void addInvalidMember() throws Exception{
        build(1, "invalidMember");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        groups[1].addMember("invalidMember");
        items[1].addReaderGroup(groups[1]);

        mvc.perform(post(createUri,  clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isBadRequest());

        groups[1].removeMember("invalidMember");
        groups[1].addMember(USERS[0].getUserId());

        mvc.perform(post(createUri,  clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isBadRequest());

        groups[1].removeMember(USERS[0].getUserId());
        groups[1].addMember(USERS[2].getUserId());

        items[1] = createTestItem(1);

        deleteEntries();
    }

    @Test
    void addMemberInvalidGroupId() throws Exception{

        mvc.perform(put(addGroupMemberUri, "54", USERS[2].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    void addMemberByUnauthorizedUser() throws Exception{
        build(1, "addMemberByUnauthorizedUser");

        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        groups[1].addMember(USERS[2].getUserId());
        items[1].addReaderGroup(groups[1]);
        items[1] = createTestItem(1);

        mvc.perform(get(findItemByIdUri, items[1].getId(), clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk());

        mvc.perform(put(updateTestItemUri, clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[1])))
                .andExpect(status().isUnauthorized());

        MvcResult resp = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        mvc.perform(put(addGroupMemberUri, groups[1].getId(), USERS[3].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[3].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        deleteEntries();
    }

    @Test
    void removeMember() throws Exception{
        build(1, "removeMember");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        groups[1].addMember(USERS[2].getUserId());
        items[1].addReaderGroup(groups[1]);
        items[1] = createTestItem(1);

        groups[1] = items[1].getReaderGroups().stream()
                        .filter(g -> g.getName().equals(groups[1].getName()))
                        .findFirst().orElse(null);

        mvc.perform(get(findItemByIdUri, items[1].getId(), clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        mvc.perform(delete(removeGroupMemberUri, groups[1].getId(), USERS[2].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        mvc.perform(get(findItemByIdUri, items[1].getId(), clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        deleteEntries();
    }

    @Test
    void removeMemberByMember() throws Exception{
        build(1, "removeMemberByMember");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        groups[1].addMember(USERS[2].getUserId());
        items[1].addReaderGroup(groups[1]);
        items[1] = createTestItem(1);

        groups[1] = items[1].getReaderGroups().stream()
                .filter(g -> g.getName().equals(groups[1].getName()))
                .findFirst().orElse(null);
        assertNotNull(groups[1]);
        assertTrue(groups[1].getMembers().contains(USERS[2].getUserId()));

        MvcResult resp = mvc.perform(delete(removeGroupMemberUri, groups[1].getId(), USERS[2].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);
        assertFalse(groups[1].getMembers().contains(USERS[2].getUserId()));

        deleteEntries();
    }

    @Test
    void policy() throws Exception {
        build(1, "policy");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        groups[1].addMember(USERS[2].getUserId());
        items[1].addReaderGroup(groups[1]);
        items[1] = createTestItem(1);

        MvcResult resp = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] =  json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        mvc.perform(put(addGroupMemberUri, groups[1].getId(), USERS[3].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        Map<String, String> body = Map.of("userAccessPolicy", DbUserAccessPolicy.MANAGE_BY_ALL.toString());
        resp = mvc.perform(put(updateGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);
        assertEquals(DbUserAccessPolicy.MANAGE_BY_ALL, groups[1].getUserAccessPolicy());

        resp = mvc.perform(put(addGroupMemberUri, groups[1].getId(), USERS[3].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[2].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);
        assertTrue(groups[1].getMembers().contains(USERS[3].getUserId()));

        deleteEntries();
    }

    @Test
    void updatePolicyInvalid() throws Exception{
        build(1, "updatePolicyInvalid");
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        items[1].addReaderGroup(groups[1]);
        items[1] = createTestItem(1);

        MvcResult resp = mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();
        groups[1] = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);

        Map<String, String> body = Map.of("policy", "NOT_VALID_POLICY");
        mvc.perform(put(updateGroupUri, groups[1].getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[1].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        deleteEntries();
    }

    @Test
    void findByService() throws Exception{
        build(1, "findByService");

        groups[1].setServiceAccessPolicy(DbServiceAccessPolicy.SERVICE_READ);
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_OWNER_ONLY);
        items[1].addReaderGroup(groups[1]);

        items[1] = createTestItem(1);
        groups[1] = findGroupByName(groups[1].getName(), USERS[0].getToken());

        deleteEntries();
    }

    @Test
    void findByServiceUnauthorized() throws Exception{
        build(1, "findByServiceUnauthorized");

        groups[1].setServiceAccessPolicy(DbServiceAccessPolicy.NO_SERVICE);
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        items[1].addReaderGroup(groups[1]);

        items[1] = createTestItem(1);

        mvc.perform(get(findGroupByNameUri, groups[1].getName())
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[0].getToken()))
                .andExpect(status().isUnauthorized());

        deleteEntries();
    }

    @Test
    void updateByService() throws Exception{
        build(1, "editByService");

        groups[1].setServiceAccessPolicy(DbServiceAccessPolicy.SERVICE_READ);
        groups[1].setUserAccessPolicy(DbUserAccessPolicy.MANAGE_BY_ALL);
        items[1].addReaderGroup(groups[1]);
        items[1] = createTestItem(1);

        groups[1] = findGroupByName(groups[1].getName(), USERS[0].getToken());

        Map<String, String> body = Map.of("serviceAccessPolicy", DbServiceAccessPolicy.SERVICE_WRITE.toString());
        mvc.perform(put(updateGroupUri, groups[1].getId())
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[0].getToken())
                        .content(json.writeValueAsString(body))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        mvc.perform(put(addGroupMemberUri, groups[1].getId(), USERS[2].getUserId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[0].getToken())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        groups[1] = updateGroup(groups[1].getId(), body, USERS[1].getToken());
        groups[1] = addMember(groups[1].getId(), USERS[2].getUserId(), USERS[0].getToken());

        deleteEntries();
    }

    private ItemTypeA createTestItem(int c) throws Exception {
        MvcResult resp = mvc.perform(post(createUri,clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + USERS[c].getToken())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(items[c])))
                .andExpect(status().isOk()).andReturn();
        return json.readValue(resp.getResponse().getContentAsString(), ItemTypeA.class);
    }

    private DbGroup findGroupByName(String groupName, String token) throws Exception{
        MvcResult resp = mvc.perform(get(findGroupByNameUri, groupName)
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        DbGroup result = json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);
        assertNotNull(result);
        assertNotNull(result.getId());

        return result;
    }

    private DbGroup updateGroup(Long groupId, Map<String, String> body, String token) throws Exception{
        MvcResult resp = mvc.perform(put(updateGroupUri, groupId)
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andReturn();

        return json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);
    }

    private DbGroup addMember(Long groupId, String userId, String token) throws Exception{
        MvcResult resp = mvc.perform(put(addGroupMemberUri, groupId, userId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()).andReturn();

        return json.readValue(resp.getResponse().getContentAsString(), DbGroup.class);
    }

    @BeforeAll
    static public void setUp(
            @Autowired UtilsBox utils
            ) throws HttpStatusCodeException {
        USERS = utils.getTestUsers(3, "schema.DbGroupTest");
    }

    @AfterAll
    static public void tearDown(@Autowired UtilsBox utils) {
        utils.deleteTestUsers(USERS);
    }

    private ItemTypeA getItem(String username, String jwtToken) throws Exception {
        Map<String, String> body = Map.of("username", username);

        MvcResult resp = mvc.perform(post(findTestItemUri, clazzName)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andReturn();

        return  json.readValue(resp.getResponse().getContentAsString(), ItemTypeA.class);
    }
}