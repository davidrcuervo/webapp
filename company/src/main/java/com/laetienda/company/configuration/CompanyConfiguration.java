package com.laetienda.company.configuration;

import com.laetienda.lib.service.ToolBoxService;
import com.laetienda.lib.service.ToolBoxServiceImpl;
import com.laetienda.utils.api.*;
import com.laetienda.utils.lib.UtilsBox;
import com.laetienda.utils.lib.UtilsBoxImplementation;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class CompanyConfiguration {

    private final RestClient client;
    private final ObjectMapper json;
    private final Environment env;
    private final OAuth2AuthorizedClientManager authorizedClientManager;

    public CompanyConfiguration(
            RestClient restClient,
            ObjectMapper mapper,
            Environment environment,
            OAuth2AuthorizedClientManager oAuth2AuthorizedClientManager
    ){
        this.client = restClient;
        this.json = mapper;
        this.env = environment;
        this.authorizedClientManager = oAuth2AuthorizedClientManager;
    }

    @Bean
    public ToolBoxService getToolBoxService() {
        return new ToolBoxServiceImpl();
    }

    @Bean
    public ApiSchema getApiSchema(ToolBoxService tb) {
        return new ApiSchemaImplementation(client, json, tb);
    }

    @Bean
    public ApiUser getApiUser(ToolBoxService tb){
        return new ApiUserImplementation(client, env, json, tb);
    }

    @Bean
    public ApiSchemaGroup getApiSchemaGroup(ToolBoxService tb){
        return new ApiSchemaGroupImplementation(client, tb);
    }

    @Bean
    public ApiMessenger getApiMessenger() {
        return new ApiMessengerImplementation(client);
    }

    @Bean
    public UtilsBox getUtilsBox(ApiUser apiUser){
        return new UtilsBoxImplementation(apiUser, authorizedClientManager);
    }
}
