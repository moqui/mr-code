package android.content.res;
import java.io.*;
import java.nio.charset.StandardCharsets;
public class AssetManager {
    public InputStream open(String name) throws IOException {
        String text = fake.Device.now.assets.get(name);
        if (text == null) throw new FileNotFoundException(name);
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }
}
