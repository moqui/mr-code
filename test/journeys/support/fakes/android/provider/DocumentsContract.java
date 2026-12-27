package android.provider;
import android.net.Uri;
public final class DocumentsContract {
    public static final String EXTRA_LOADING = "loading";
    public static final class Document {
        public static final String COLUMN_DOCUMENT_ID = "document_id", COLUMN_DISPLAY_NAME = "_display_name", COLUMN_MIME_TYPE = "mime_type", COLUMN_SIZE = "_size";
        public static final String MIME_TYPE_DIR = fake.Documents.DIR;
    }
    public static String getTreeDocumentId(Uri tree) { String[] p = tree.toString().split("/"); return p[4]; }
    public static Uri buildChildDocumentsUriUsingTree(Uri tree, String id) { return Uri.parse(tree + "/document/" + id + "/children"); }
    public static Uri buildDocumentUriUsingTree(Uri tree, String id) { return Uri.parse(tree + "/document/" + id); }
}
