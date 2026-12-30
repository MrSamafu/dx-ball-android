package io.github.mrsamafu.dxball;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import io.github.mrsamafu.dxball.core.GameData;
import io.github.mrsamafu.dxball.core.Installer;
import io.github.mrsamafu.dxball.core.SevenZip;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Copies the files that the engine needs from the player's DX-Ball folder, archive or installer into private storage. */
final class Importer {
    private static final long MAX_FILE = 4L << 20;
    private static final int MAX_FILES = 200;
    private static final int MAX_DEPTH = 3;
    private static final int MAX_OTHERS = 5;
    private static final String KEY_FILE = "default.bds";

    private final ContentResolver resolver;
    private final File target;
    private final File work;
    /** Archives and installers seen while looking for a folder that holds the game itself. */
    private final List<Uri> others = new ArrayList<>();
    private int copied;

    Importer(ContentResolver resolver, File target) {
        this.resolver = resolver;
        this.target = target;
        work = new File(target.getParentFile(), target.getName() + ".new");
    }

    /** Imports, checks that the copy can be played, then puts it in place of the former one. */
    GameData run(Uri source, boolean folder) throws IOException {
        return run(source, folder, null);
    }

    /** The same for a file that is being downloaded. */
    GameData run(InputStream download) throws IOException {
        return run(null, false, download);
    }

    private GameData run(Uri source, boolean folder, InputStream download) throws IOException {
        delete(work);
        if (!work.mkdirs()) throw new IOException("cannot write");
        try {
            if (folder) fromFolder(source);
            else if (download != null) fromStream(download);
            else fromFile(source);
            GameData data = new GameData(work);
            delete(target);
            if (!work.renameTo(target)) throw new IOException("cannot write");
            return data;
        } finally {
            delete(work);
        }
    }

    private void fromFolder(Uri tree) throws IOException {
        if (searchFolder(tree, DocumentsContract.getTreeDocumentId(tree), 0)) return;
        IOException problem = null;
        for (Uri u : others) {
            try {
                fromFile(u);
            } catch (IOException e) {
                problem = e;
            }
            if (haveBoards()) return;
        }
        if (problem != null) throw problem;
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
                } else if (mayHoldGame(name) && others.size() < MAX_OTHERS) {
                    others.add(DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)));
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

    private void fromFile(Uri uri) throws IOException {
        fromStream(open(uri));
    }

    /** Reads an archive or the original installer, told apart by how the file starts. */
    private void fromStream(InputStream source) throws IOException {
        try (BufferedInputStream in = new BufferedInputStream(source)) {
            in.mark(2);
            int start = in.read() << 8 | in.read();
            in.reset();
            if (start == ('P' << 8 | 'K')) {
                fromZip(in);
            } else if (start == ('M' << 8 | 'Z')) {
                fromInstaller(readAll(in));
            } else if (start == ('7' << 8 | 'z')) {
                byte[] archive = readAll(in);
                if (archive == null) throw new SevenZip.UnsupportedException("too large");
                for (Map.Entry<String, byte[]> f : SevenZip.read(archive).entrySet()) {
                    fromArchive(f.getKey(), new ByteArrayInputStream(f.getValue()));
                }
            } else {
                throw new SevenZip.UnsupportedException("unknown kind of file");
            }
        }
    }

    /** Takes one file of an archive: a file of the game, or the installer that holds them. */
    private void fromArchive(String path, InputStream in) throws IOException {
        // Only the last part of the path counts, so an entry cannot name a file outside our folder.
        String p = path.replace('\\', '/');
        String name = p.substring(p.lastIndexOf('/') + 1);
        if (GameData.wants(name)) copy(in, name);
        else if (isInstallerName(name) && !haveBoards()) fromInstaller(readAll(in));
    }

    private boolean haveBoards() {
        return new File(work, KEY_FILE).exists();
    }

    private void fromInstaller(byte[] program) throws IOException {
        if (program == null) return;
        for (Map.Entry<String, byte[]> f : Installer.extract(program).entrySet()) {
            copy(new ByteArrayInputStream(f.getValue()), f.getKey());
        }
    }

    /** The whole file, or null when it is too large to be DX-Ball. */
    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 20);
        byte[] buf = new byte[16384];
        for (int n; (n = in.read(buf)) > 0; ) {
            if (out.size() + n > Installer.MAX_SIZE) return null;
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private void fromZip(InputStream source) throws IOException {
        try (ZipInputStream in = new ZipInputStream(source)) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                if (!e.isDirectory()) fromArchive(e.getName(), in);
            }
        } catch (IllegalArgumentException e) {
            throw new IOException(e);
        }
    }

    private static boolean isInstallerName(String name) {
        String n = GameData.key(name);
        return n.endsWith(".exe") && !n.equals("dxball.exe") && !n.equals("unwise.exe");
    }

    /** Among the files of a folder, only those that DX-Ball's name points to are worth opening. */
    private static boolean mayHoldGame(String name) {
        String n = GameData.key(name);
        return n.contains("ball") && (n.endsWith(".zip") || n.endsWith(".7z") || isInstallerName(n));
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
        try (OutputStream out = new FileOutputStream(new File(work, GameData.key(name)))) {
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
