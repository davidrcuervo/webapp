package com.laetienda.bin;

import org.springframework.cloud.context.encrypt.EncryptorFactory;
import org.springframework.security.crypto.encrypt.TextEncryptor;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.util.concurrent.Callable;

@Command(
        name = "cipher",
        mixinStandardHelpOptions = true,               // adds -h/--help and -V/--version
        version = "cipher 1.0",
        description = {
                "Encrypts or decrypts Spring Cloud {cipher} values.",
                "If <input> starts with {cipher} it is decrypted, otherwise it is encrypted.",
                ""
        },
        footer = {
                "",
                "Examples:",
                "  cipher myPassword                        prints {cipher}5b1e...",
                "  cipher '{cipher}5b1e...'                 prints myPassword",
                "  cipher -s a1b2c3d4 -k s3cr3t myPassword  explicit salt and key"
        })
public class Cipher implements Callable<Integer> {

    private static final String PREFIX = "{cipher}";

    private static final String SALT_PROPERTY = "webapp.encrypt.salt";
    private static final String SALT_ENV      = "ENCRYPT_SALT";
    private static final String SALT_DEFAULT  = "deadbeef";

    private static final String KEY_PROPERTY  = "webapp.encrypt.key";
    private static final String KEY_ENV       = "ENCRYPT_KEY";
    private static final String KEY_DEFAULT   = "secret";

    @Option(names = {"-s", "--salt"}, paramLabel = "<hex>",
            description = {
                    "Hex salt (characters 0-9 a-f). If omitted, uses in order:",
                    "  -D" + SALT_PROPERTY + ", $" + SALT_ENV + ", '" + SALT_DEFAULT + "'"
            })
    private String salt;

    @Option(names = {"-k", "--key"}, paramLabel = "<key>",
            description = {
                    "Encryption key. If omitted, uses in order:",
                    "  -D" + KEY_PROPERTY + ", $" + KEY_ENV + ", '" + KEY_DEFAULT + "'"
            })
    private String key;

    @Parameters(index = "0", paramLabel = "<input>",
            description = "Text to encrypt, or a {cipher}... value to decrypt.")
    private String input;

    @Override
    public Integer call() {
        String resolvedSalt = resolve(salt, SALT_PROPERTY, SALT_ENV, SALT_DEFAULT);
        String resolvedKey  = resolve(key,  KEY_PROPERTY,  KEY_ENV,  KEY_DEFAULT);

        if (isBlank(key) && isBlank(System.getProperty(KEY_PROPERTY)) && isBlank(System.getenv(KEY_ENV))) {
            System.err.println("warning: no key given, using the default key '" + KEY_DEFAULT + "'");
        }

        // The same encryptor Spring Cloud builds from encrypt.key / encrypt.salt at startup
        TextEncryptor encryptor = new EncryptorFactory(resolvedSalt).create(resolvedKey);

        if (input.startsWith(PREFIX)) {
            System.out.println(encryptor.decrypt(input.substring(PREFIX.length())));
        } else {
            System.out.println(PREFIX + encryptor.encrypt(input));
        }
        return 0;
    }

    /** Option value -> -D system property -> environment variable -> default. Blank counts as not set. */
    private static String resolve(String option, String property, String env, String defaultValue) {
        if (!isBlank(option)) return option;
        String fromProperty = System.getProperty(property);
        if (!isBlank(fromProperty)) return fromProperty;
        String fromEnv = System.getenv(env);
        if (!isBlank(fromEnv)) return fromEnv;
        return defaultValue;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new Cipher())
                // Show "error: <message>" instead of a stack trace (e.g. wrong key when decrypting)
                .setExecutionExceptionHandler((ex, cmd, parseResult) -> {
                    cmd.getErr().println("error: " + ex.getMessage());
                    return 1;
                })
                .execute(args);
        System.exit(exitCode);
    }
}
