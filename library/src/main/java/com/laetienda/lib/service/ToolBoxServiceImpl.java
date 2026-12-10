package com.laetienda.lib.service;

import com.laetienda.lib.options.Attention;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.NoSuchPaddingException;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Component
public class ToolBoxServiceImpl implements ToolBoxService {
    final private static Logger log = LoggerFactory.getLogger(ToolBoxServiceImpl.class);
    private static final SecureRandom secureRandom = new SecureRandom(); //threadsafe
    private static final Base64.Encoder base64Encoder = Base64.getUrlEncoder(); //threadsafe

    @Override
    public String newToken(int length) {
        byte[] randomBytes = new byte[length];
        secureRandom.nextBytes(randomBytes);
        return base64Encoder.encodeToString(randomBytes);
    }

    @Override
    public String encrypt(String strToEncrypt, String secret) {

        SecretKeySpec secretKeySpec = setKey(secret);
        String result = null;

        try {
            Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKeySpec);
            result = Base64.getUrlEncoder().encodeToString(cipher.doFinal(strToEncrypt.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | NoSuchPaddingException | InvalidKeyException | IllegalBlockSizeException |
                 BadPaddingException e) {
            log.error(e.getMessage(), e);
            throw new RuntimeException(e);
        }

        return result;
    }

    @Override
    public String decrypt(String strToDecrypt, String secret) {
        String result = null;

        SecretKeySpec secretKeySpec = setKey(secret);
        try {
            Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, secretKeySpec);

            result = new String(cipher.doFinal(Base64.getUrlDecoder().decode(strToDecrypt)));
        } catch (NoSuchAlgorithmException | NoSuchPaddingException | InvalidKeyException | IllegalBlockSizeException |
                 BadPaddingException e) {
            throw new RuntimeException(e);
        }

        return result;
    }

    @Override
    public String getEncode64(String username, String password) {
        String creds = String.format("%s:%s", username, password);
        String result = Base64.getEncoder().encodeToString(creds.getBytes());
        return "Basic " + result;
    }

    @Override
    public RestClient getHttpClient() {
        return RestClient.builder().build();
    }

    @Override
    public RestClient getHttpClient(String username, String password) {

        return RestClient.builder()
                .defaultHeader(HttpHeaders.AUTHORIZATION, this.getEncode64(username, password))
                .build();
    }

    private SecretKeySpec setKey(String secret){
        byte[] key = null;
        MessageDigest sha = null;
        SecretKeySpec secretKeySpec;

        try {
            sha = MessageDigest.getInstance("SHA-1");
            key = sha.digest(secret.getBytes(StandardCharsets.UTF_8));
            key = Arrays.copyOf(key, 16);
            secretKeySpec = new SecretKeySpec(key, "AES");

        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }

        return secretKeySpec;
    }

    @Override
    public String getCurrentUserId(){
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    @Override
    public String getCurrentUsername(){
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String result = null;
        if(auth instanceof OAuth2AuthenticationToken oauth2Token){
            result = oauth2Token.getName();

        } else if(auth instanceof JwtAuthenticationToken jwtToken){
            if(jwtToken.getTokenAttributes().get("preferred_username") instanceof String preferredUsername){
                result = preferredUsername;
            }

        } else {
            return auth.getName();
        }
        log.debug("TOOLBOX::getCurrentUsername. $userId: {}", result);
        return result;
    }

    @Override
    public boolean hasAuthority(String authority) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if(authentication == null || !authentication.isAuthenticated()){
            return false;

        }else{
            return authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .anyMatch(aut -> aut.equals(authority));
        }
    }

    @Override
    public void isServiceIfNotThrowException() throws HttpServerErrorException {
        String username = this.getCurrentUsername();
        log.debug("TOOLBOX::isServiceIfNotThrowException | $user: {}", username);

        if(!hasAuthority("role_service")) {
            log.warn("TOOLBOX::isServiceIfNotThrowException | {}", Attention.NO_SERVICE.getError(username));
            throw new HttpClientErrorException(
                    HttpStatus.UNAUTHORIZED,
                    Attention.NO_SERVICE.getMessage(username)
            );
        }
    }

    @Override
    public String setAddressParams(Map<String, String> params, String address, Object... uriComponents) {

        if(params == null) {
            params = new HashMap<>();
        }

        MultiValueMap<String, String> queryParams = new LinkedMultiValueMap<>();
        queryParams.setAll(params);

        return UriComponentsBuilder.fromUriString(address)
                .queryParams(queryParams)
                .buildAndExpand(uriComponents)
                .toUriString();
    }

    public static void main(String args[]){
        ToolBoxServiceImpl tb = new ToolBoxServiceImpl();
        String secret = System.getProperty("jasypt.encryptor.password");
        System.out.println(String.format("Secret has: %s", secret));
        String encrypted = tb.encrypt("oY33NQPEdrOIrhxR", secret);
        System.out.println(String.format("Encrypted: %s", encrypted));
        String decrypted = tb.decrypt(encrypted, secret);
        System.out.println(String.format("Decrypt(%s): %s", encrypted, decrypted));
    }
}
