package fake;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.function.Function;
import javax.net.ssl.HttpsURLConnection;

/**
 * Routes every http and https request of the JVM to the network of the running step: the system property map entry
 * "journey.net", a Function of {method, url, body} to {status, body}. It throws UncheckedIOException for a network
 * failure. With no network, a request fails: no step reaches the real network.
 * Installed once per JVM by journeys.Journey (fake.Network sets the entry for a step).
 */
public final class Wire implements URLStreamHandlerFactory {
    public URLStreamHandler createURLStreamHandler(String protocol) {
        if (!protocol.equals("https") && !protocol.equals("http")) return null;
        return new URLStreamHandler() {
            protected URLConnection openConnection(URL u) { return new Call(u); }
            protected URLConnection openConnection(URL u, Proxy p) { return new Call(u); }
        };
    }
    static final class Call extends HttpsURLConnection {
        final ByteArrayOutputStream body = new ByteArrayOutputStream();
        String[] answer;
        Call(URL u) { super(u); }
        @SuppressWarnings("unchecked")
        void send() throws IOException {
            if (answer != null) return;
            Object net = System.getProperties().get("journey.net");
            if (net == null) throw new ConnectException("No network in a journey");
            try {
                answer = ((Function<String[], String[]>) net).apply(new String[]{
                    getRequestMethod(), url.toString(), body.toString(StandardCharsets.UTF_8), String.valueOf(getInstanceFollowRedirects()),
                    String.valueOf(getConnectTimeout()), String.valueOf(getReadTimeout())});
            } catch (UncheckedIOException e) { throw e.getCause(); }
        }
        public void connect() {}
        public void disconnect() {}
        public boolean usingProxy() { return false; }
        public OutputStream getOutputStream() { return body; }
        public int getResponseCode() throws IOException { send(); return Integer.parseInt(answer[0]); }
        public InputStream getInputStream() throws IOException {
            send();
            if (answer[0].charAt(0) != '2') throw new IOException("HTTP " + answer[0]);
            return new ByteArrayInputStream(answer[1].getBytes(StandardCharsets.UTF_8));
        }
        public InputStream getErrorStream() { return null; }
        public String getCipherSuite() { return "TLS_AES_128_GCM_SHA256"; }
        public java.security.cert.Certificate[] getLocalCertificates() { return null; }
        public java.security.cert.Certificate[] getServerCertificates() { return null; }
    }
}
