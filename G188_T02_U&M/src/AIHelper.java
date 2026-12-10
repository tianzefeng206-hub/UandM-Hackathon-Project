import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Scanner;

/**
 * AIHelper is the ONLY class that talks to the AI service. Every AI request in the
 * app goes through ask(String prompt).
 *
 * - Settings (API_URL, API_KEY, MODEL) are read from config.txt, never from the source code.
 * - The real key is looked up in this order:
 *     1. the environment variable UM_AI_API_KEY;
 *     2. the user's private key file  <user.home>/.umcampuscompass/api_key.txt
 *        (on Windows: C:\Users\<you>\.umcampuscompass\api_key.txt), which should
 *        be protected so only your Windows account can read it;
 *     3. config.txt (evaluator convenience - it is listed in .gitignore, so the
 *        key does not travel to GitHub).
 * - The HTTP request is made with java.net.HttpURLConnection.
 * - The JSON request is built, and the JSON reply is read, with String methods only
 *   (indexOf, substring, charAt) - no JSON library.
 * - Any problem (no key, no internet, error from the server) throws AIServiceException.
 *
 * The request uses the common "chat completions" format (OpenAI-compatible), which most
 * AI providers accept. Put your provider's address and model name in config.txt.
 */
public class AIHelper {
    public static final String KEY_FILE = System.getProperty("user.home") + "/.umcampuscompass/api_key.txt";
    public static final String KEY_ENV_VAR = "UM_AI_API_KEY";

    private String apiUrl = "";
    private String apiKey = "";
    private String model = "";
    private String keySource = "none";
    private String configFile;

    public AIHelper(String configFile) {
        this.configFile = configFile;
        loadConfig();
    }

    /** Reads KEY=VALUE lines from config.txt. Lines starting with # are comments. */
    public void loadConfig() {
        apiUrl = "";
        apiKey = "";
        model = "";
        keySource = "none";
        try {
            Scanner in = new Scanner(new File(configFile));
            while (in.hasNextLine()) {
                String line = in.nextLine().trim();
                int eq = line.indexOf('=');
                if (line.isEmpty() || line.startsWith("#") || eq == -1) {
                    continue;
                }
                String key = line.substring(0, eq).trim().toUpperCase();
                String value = line.substring(eq + 1).trim();
                if (key.equals("API_URL")) {
                    apiUrl = value;
                } else if (key.equals("API_KEY")) {
                    apiKey = value;
                } else if (key.equals("MODEL")) {
                    model = value;
                }
            }
            in.close();
        } catch (FileNotFoundException e) {
            System.out.println("config.txt not found - the AI assistant will use offline answers.");
        }
        // A key outside the project (environment variable or private file) is preferred,
        // so the real key does not travel with the project folder or the zip.
        String hidden = findHiddenKey();
        if (hidden != null && !hidden.isEmpty()) {
            apiKey = hidden;
        } else if (!apiKey.isEmpty() && !apiKey.equalsIgnoreCase("PUT_YOUR_API_KEY_HERE")) {
            keySource = "config.txt";
        }
    }

    /**
     * Looks for the API key outside the project folder, so it is never in the zip
     * or on GitHub: first the environment variable UM_AI_API_KEY, then the user's
     * private file .umcampuscompass/api_key.txt in the user's home folder.
     * Returns null when neither holds a key.
     */
    private String findHiddenKey() {
        String env = System.getenv(KEY_ENV_VAR);
        if (env != null && !env.trim().isEmpty()) {
            keySource = "environment variable " + KEY_ENV_VAR;
            return env.trim();
        }
        File f = new File(KEY_FILE);
        if (f.exists()) {
            try {
                Scanner in = new Scanner(f, "UTF-8");
                if (in.hasNextLine()) {
                    String line = in.nextLine().trim();
                    in.close();
                    if (!line.isEmpty()) {
                        keySource = "private key file";
                        return line;
                    }
                }
                in.close();
            } catch (IOException e) {
                System.out.println("Could not read the private key file: " + e.getMessage());
            }
        }
        return null;
    }

    /** Where the key came from, shown on the AI screen ("private key file", "config.txt", ...). */
    public String getKeySource() { return keySource; }

    /** True when config.txt has an address, a real key and a model. */
    public boolean isConfigured() {
        return !apiUrl.isEmpty() && !model.isEmpty() && !apiKey.isEmpty()
                && !apiKey.equalsIgnoreCase("PUT_YOUR_API_KEY_HERE");
    }

    public String getModel() { return model; }

    /**
     * Sends the prompt to the AI service and returns the reply text.
     * @throws AIServiceException when the key or the internet connection is not available
     */
    public String ask(String prompt) throws AIServiceException {
        if (!isConfigured()) {
            throw new AIServiceException("No AI API key found. Add API_URL, API_KEY and MODEL to config.txt.");
        }
        String body = "{\"model\":\"" + escapeJson(model) + "\","
                + "\"temperature\":0.4,"
                + "\"messages\":[{\"role\":\"user\",\"content\":\"" + escapeJson(prompt) + "\"}]}";
        HttpURLConnection conn = null;
        try {
            URL url = java.net.URI.create(apiUrl).toURL();
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(10000);       // 10 s to connect
            conn.setReadTimeout(60000);          // 60 s to answer
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);

            OutputStream out = conn.getOutputStream();
            out.write(body.getBytes("UTF-8"));
            out.close();

            int status = conn.getResponseCode();
            InputStream stream = status >= 200 && status < 300 ? conn.getInputStream() : conn.getErrorStream();
            String reply = readAll(stream);
            if (status < 200 || status >= 300) {
                String message = extractString(reply, "\"message\"");
                throw new AIServiceException("The AI service answered with error " + status
                        + (message == null ? "" : ": " + message));
            }
            String content = extractString(reply, "\"content\"");
            if (content == null || content.trim().isEmpty()) {
                throw new AIServiceException("The AI service sent an empty or unexpected reply.");
            }
            return content.trim();
        } catch (IOException e) {
            throw new AIServiceException("Cannot reach the AI service (" + e.getClass().getSimpleName()
                    + "). Check your internet connection.");
        } catch (IllegalArgumentException e) {
            throw new AIServiceException("API_URL in config.txt is not a valid web address.");
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readAll(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line = reader.readLine();
        while (line != null) {
            sb.append(line).append('\n');
            line = reader.readLine();
        }
        reader.close();
        return sb.toString();
    }

    /** Makes text safe to put inside a JSON string: escapes \ " and control characters. */
    public static String escapeJson(String text) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                sb.append("\\\"");
            } else if (c == '\\') {
                sb.append("\\\\");
            } else if (c == '\n') {
                sb.append("\\n");
            } else if (c == '\r') {
                sb.append("\\r");
            } else if (c == '\t') {
                sb.append("\\t");
            } else if (c < 32) {
                sb.append(String.format("\\u%04x", (int) c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Finds "key": "value" in a JSON text and returns the value with escapes decoded,
     * or null if the key is not there. Only String methods are used.
     * Example: extractString("{\"content\":\"Hi\\nthere\"}", "\"content\"") returns "Hi" + newline + "there".
     */
    public static String extractString(String json, String quotedKey) {
        int keyPos = json.indexOf(quotedKey);
        while (keyPos != -1) {
            int i = keyPos + quotedKey.length();
            while (i < json.length() && (json.charAt(i) == ' ' || json.charAt(i) == '\n' || json.charAt(i) == '\r')) {
                i++;
            }
            if (i < json.length() && json.charAt(i) == ':') {
                i++;
                while (i < json.length() && (json.charAt(i) == ' ' || json.charAt(i) == '\n' || json.charAt(i) == '\r')) {
                    i++;
                }
                if (i < json.length() && json.charAt(i) == '"') {
                    return readJsonString(json, i + 1);
                }
            }
            keyPos = json.indexOf(quotedKey, keyPos + 1);    // e.g. "content": null - try the next one
        }
        return null;
    }

    /** Reads a JSON string starting just after its opening quote, decoding \n, \", \\, \\uXXXX. */
    private static String readJsonString(String json, int start) {
        StringBuilder sb = new StringBuilder();
        int i = start;
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\\' && i + 1 < json.length()) {
                char n = json.charAt(i + 1);
                if (n == 'n') {
                    sb.append('\n');
                } else if (n == 't') {
                    sb.append('\t');
                } else if (n == 'r') {
                    // skip
                } else if (n == 'u' && i + 5 < json.length()) {
                    try {
                        sb.append((char) Integer.parseInt(json.substring(i + 2, i + 6), 16));
                    } catch (NumberFormatException e) {
                        sb.append('?');
                    }
                    i = i + 4;
                } else {
                    sb.append(n);           // \" \\ \/
                }
                i = i + 2;
            } else {
                sb.append(c);
                i++;
            }
        }
        return sb.toString();
    }
}
