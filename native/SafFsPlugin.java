package com.jto.onmnotes;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.UriPermission;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.util.Base64;

import androidx.activity.result.ActivityResult;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Gives the web app real folder access on Android (Storage Access Framework).
 * Every call identifies a file or folder by the tree URI the user picked plus a document id.
 */
@CapacitorPlugin(name = "SafFs")
public class SafFsPlugin extends Plugin {

    private static final String[] COLS = {
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_SIZE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED
    };

    private ContentResolver cr() {
        return getContext().getContentResolver();
    }

    private Uri docUri(String tree, String docId) {
        return DocumentsContract.buildDocumentUriUsingTree(Uri.parse(tree), docId);
    }

    private String queryName(Uri uri) {
        try (Cursor c = cr().query(uri, new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {
        }
        return null;
    }

    private JSObject row(Cursor c) {
        JSObject o = new JSObject();
        o.put("docId", c.getString(0));
        o.put("name", c.getString(1));
        String mime = c.getString(2);
        o.put("dir", DocumentsContract.Document.MIME_TYPE_DIR.equals(mime));
        o.put("size", c.isNull(3) ? 0L : c.getLong(3));
        o.put("mtime", c.isNull(4) ? 0L : c.getLong(4));
        return o;
    }

    /* ---------- pick a folder ---------- */
    @PluginMethod
    public void pick(PluginCall call) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        startActivityForResult(call, i, "pickResult");
    }

    @ActivityCallback
    private void pickResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null || result.getData().getData() == null) {
            call.reject("cancelled");
            return;
        }
        Uri tree = result.getData().getData();
        try {
            cr().takePersistableUriPermission(tree,
                Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Exception e) {
            call.reject("Could not keep access to that folder: " + e.getMessage());
            return;
        }
        String docId = DocumentsContract.getTreeDocumentId(tree);
        String name = queryName(docUri(tree.toString(), docId));
        if (name == null) name = docId;
        JSObject o = new JSObject();
        o.put("tree", tree.toString());
        o.put("docId", docId);
        o.put("name", name);
        call.resolve(o);
    }

    @PluginMethod
    public void hasPermission(PluginCall call) {
        String tree = call.getString("tree");
        boolean ok = false;
        if (tree != null) {
            for (UriPermission p : cr().getPersistedUriPermissions()) {
                if (p.getUri().toString().equals(tree) && p.isReadPermission() && p.isWritePermission()) {
                    ok = true;
                    break;
                }
            }
        }
        JSObject o = new JSObject();
        o.put("granted", ok);
        call.resolve(o);
    }

    /* ---------- list / stat ---------- */
    @PluginMethod
    public void list(PluginCall call) {
        String tree = call.getString("tree"), docId = call.getString("docId");
        if (tree == null || docId == null) {
            call.reject("Missing folder");
            return;
        }
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(Uri.parse(tree), docId);
        JSArray arr = new JSArray();
        try (Cursor c = cr().query(children, COLS, null, null, null)) {
            while (c != null && c.moveToNext()) arr.put(row(c));
        } catch (Exception e) {
            call.reject("NotFoundError: " + e.getMessage());
            return;
        }
        JSObject o = new JSObject();
        o.put("entries", arr);
        call.resolve(o);
    }

    @PluginMethod
    public void stat(PluginCall call) {
        String tree = call.getString("tree"), docId = call.getString("docId");
        if (tree == null || docId == null) {
            call.reject("Missing file");
            return;
        }
        try (Cursor c = cr().query(docUri(tree, docId), COLS, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                call.resolve(row(c));
                return;
            }
        } catch (Exception ignored) {
        }
        call.reject("NotFoundError");
    }

    /* ---------- read / write ---------- */
    @PluginMethod
    public void read(PluginCall call) {
        String tree = call.getString("tree"), docId = call.getString("docId");
        boolean b64 = Boolean.TRUE.equals(call.getBoolean("base64", false));
        if (tree == null || docId == null) {
            call.reject("Missing file");
            return;
        }
        try (InputStream in = cr().openInputStream(docUri(tree, docId))) {
            if (in == null) {
                call.reject("NotFoundError");
                return;
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            byte[] bytes = bos.toByteArray();
            JSObject o = new JSObject();
            o.put("data", b64 ? Base64.encodeToString(bytes, Base64.NO_WRAP) : new String(bytes, StandardCharsets.UTF_8));
            call.resolve(o);
        } catch (Exception e) {
            call.reject("NotFoundError: " + e.getMessage());
        }
    }

    @PluginMethod
    public void write(PluginCall call) {
        String tree = call.getString("tree"), docId = call.getString("docId");
        String data = call.getString("data", "");
        boolean b64 = Boolean.TRUE.equals(call.getBoolean("base64", false));
        if (tree == null || docId == null) {
            call.reject("Missing file");
            return;
        }
        try {
            byte[] bytes = b64 ? Base64.decode(data, Base64.DEFAULT) : data.getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = cr().openOutputStream(docUri(tree, docId), "wt")) {
                if (out == null) {
                    call.reject("Could not open the file for writing");
                    return;
                }
                out.write(bytes);
                out.flush();
            }
            call.resolve();
        } catch (Exception e) {
            call.reject("Could not save: " + e.getMessage());
        }
    }

    /* ---------- create / delete ---------- */
    @PluginMethod
    public void create(PluginCall call) {
        String tree = call.getString("tree"), parent = call.getString("parentDocId"), name = call.getString("name");
        boolean dir = Boolean.TRUE.equals(call.getBoolean("dir", false));
        if (tree == null || parent == null || name == null) {
            call.reject("Missing details");
            return;
        }
        try {
            // a generic type keeps providers from adding their own extension to the name
            String mime = dir ? DocumentsContract.Document.MIME_TYPE_DIR : "application/octet-stream";
            Uri made = DocumentsContract.createDocument(cr(), docUri(tree, parent), mime, name);
            if (made == null) {
                call.reject("Could not create " + name);
                return;
            }
            String actual = queryName(made);
            if (actual != null && !actual.equals(name)) {
                try {
                    Uri fixed = DocumentsContract.renameDocument(cr(), made, name);
                    if (fixed != null) made = fixed;
                } catch (Exception ignored) {
                }
            }
            JSObject o = new JSObject();
            o.put("docId", DocumentsContract.getDocumentId(made));
            call.resolve(o);
        } catch (Exception e) {
            call.reject("Could not create " + name + ": " + e.getMessage());
        }
    }

    @PluginMethod
    public void remove(PluginCall call) {
        String tree = call.getString("tree"), docId = call.getString("docId");
        if (tree == null || docId == null) {
            call.reject("Missing file");
            return;
        }
        try {
            if (DocumentsContract.deleteDocument(cr(), docUri(tree, docId))) call.resolve();
            else call.reject("Could not delete");
        } catch (Exception e) {
            call.reject("Could not delete: " + e.getMessage());
        }
    }
}
