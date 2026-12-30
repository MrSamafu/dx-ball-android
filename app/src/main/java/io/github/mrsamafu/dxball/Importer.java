package io.github.mrsamafu.dxball;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import io.github.mrsamafu.dxball.core.GameData;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Copies the files that the engine needs from the player's DX-Ball folder or zip into the app's private storage. */
final class Importer {
    private static final long MAX_FILE = 4L << 20;
    private static final int MAX_FILES = 200;
    private static final int MAX_DEPTH = 3;
    private static final String KEY_FILE = "default.bds";

    private final ContentResolver resolver;
    private final File target;
    private final File work;
    private int copied;

    Importer(ContentResolver resolver, File target) {
        this.resolver = resolver;
        this.target = target;
        work = new File(target.getParentFile(), target.getName() + ".new");
    }

    /** Imports, checks that the copy can be played, then puts it in place of the former one. */
    GameData run(Uri source, boolean folder) throws IOException {
        delete(work);
        if (!work.mkdirs()) throw new IOException("cannot write");
        try {
            if (folder) fromFolder(source);
            else fromZip(source);
            GameData data = new GameData(work);
            delete(target);
            if (!work.renameTo(target)) throw new IOException("cannot write");
            return data;
        } finally {
            delete(work);
        }
    }

    private void fromFolder(Uri tree) throws IOException {
        searchFolder(tree, DocumentsContract.getTreeDocumentId(tree), 0);
    }

    /** Copies the first folder, from this one down, that holds the boards. */
    private boolean searchFolder(Uri tree, String id, int depth) throws IOException {
        List<String[]> files = new ArrayList<>();
        List<String> folders = new ArrayList<>();
        boolean found = false;
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id);
        String[] columns = {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        };
        try (Cursor c = resolver.query(children, columns, null, null, null)) {
            while (c != null && c.moveToNext()) {
                String name = c.getString(1);
                if (name == null) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))) {
                    folders.add(c.getString(0));
                } else if (GameData.wants(name)) {
                    files.add(new String[] {c.getString(0), name});
                    found |= name.equalsIgnoreCase(KEY_FILE);
                }
            }
        } catch (RuntimeException e) {
            throw new IOException(e);
        }
        if (found) {
            for (String[] f : files) {
                try (InputStream in = open(DocumentsContract.buildDocumentUriUsingTree(tree, f[0]))) {
                    copy(in, f[1]);
                }
            }
            return true;
        }
        if (depth >= MAX_DEPTH) return false;
        for (String f : folders) if (searchFolder(tree, f, depth + 1)) return true;
        return false;
    }

    private void fromZip(Uri zip) throws IOException {
        try (ZipInputStream in = new ZipInputStream(open(zip))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                String path = e.getName().replace('\\', '/');
                // Only the last part of the path counts, so an entry cannot name a file outside our folder.
                String name = path.substring(path.lastIndexOf('/') + 1);
                if (!e.isDirectory() && GameData.wants(name)) copy(in, name);
            }
        } catch (IllegalArgumentException e) {
            throw new IOException(e);
        }
    }

    private InputStream open(Uri uri) throws IOException {
        try {
            InputStream in = resolver.openInputStream(uri);
            if (in == null) throw new FileNotFoundException();
            return in;
        } catch (SecurityException e) {
            throw new IOException(e);
        }
    }

    private void copy(InputStream in, String name) throws IOException {
        if (++copied > MAX_FILES) throw new IOException("too many files");
        byte[] buf = new byte[16384];
        long total = 0;
        try (OutputStream out = new FileOutputStream(new File(work, name.toLowerCase(Locale.ROOT)))) {
            for (int n; (n = in.read(buf)) > 0; ) {
                total += n;
                if (total > MAX_FILE) throw new IOException("file too large");
                out.write(buf, 0, n);
            }
        }
    }

    static void delete(File f) {
        File[] list = f.listFiles();
        if (list != null) for (File c : list) delete(c);
        f.delete();
    }
}
