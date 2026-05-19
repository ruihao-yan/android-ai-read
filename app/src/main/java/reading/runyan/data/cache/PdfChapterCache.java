package reading.runyan.data.cache;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import reading.runyan.domain.model.Block;

/**
 * Per-chapter PDF text cache. Files live under
 *   <files-dir>/pdf_cache/<bookId>/chapter_<ordinal>.json
 *
 * Format (single object):
 *   { "blocks": [ { "o": int, "t": "PARAGRAPH", "x": "text", "p": int? } ] }
 */
public final class PdfChapterCache {

    private final Context appContext;

    public PdfChapterCache(Context appContext) {
        this.appContext = appContext.getApplicationContext();
    }

    @NonNull
    public String relPathFor(@NonNull String bookId, int chapterOrdinal) {
        return "pdf_cache/" + bookId + "/chapter_" + chapterOrdinal + ".json";
    }

    @WorkerThread
    public void write(@NonNull String relPath, @NonNull List<Block> blocks) throws IOException {
        File f = new File(appContext.getFilesDir(), relPath);
        File parent = f.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("无法创建目录：" + parent);
        }
        JSONArray arr = new JSONArray();
        for (Block b : blocks) {
            JSONObject obj = new JSONObject();
            try {
                obj.put("o", b.ordinal);
                obj.put("t", b.type.name());
                obj.put("x", b.text);
                if (b.pdfPage != null) obj.put("p", b.pdfPage.intValue());
            } catch (JSONException ignored) {
                // primitive puts can't actually throw
            }
            arr.put(obj);
        }
        JSONObject root = new JSONObject();
        try {
            root.put("blocks", arr);
        } catch (JSONException ignored) {}
        byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
        try (FileOutputStream out = new FileOutputStream(f, false)) {
            out.write(bytes);
        }
    }

    @WorkerThread
    @NonNull
    public List<Block> read(@NonNull String relPath, @NonNull String chapterId) {
        File f = new File(appContext.getFilesDir(), relPath);
        if (!f.exists()) return new ArrayList<>();
        try {
            byte[] bytes = new byte[(int) f.length()];
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                int read = 0;
                while (read < bytes.length) {
                    int n = in.read(bytes, read, bytes.length - read);
                    if (n < 0) break;
                    read += n;
                }
            }
            String json = new String(bytes, StandardCharsets.UTF_8);
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.getJSONArray("blocks");
            List<Block> out = new ArrayList<>(arr.length());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                int ord = o.getInt("o");
                Block.BlockType type;
                try {
                    type = Block.BlockType.valueOf(o.getString("t"));
                } catch (IllegalArgumentException ex) {
                    type = Block.BlockType.PARAGRAPH;
                }
                String text = o.getString("x");
                Integer page = o.has("p") ? o.getInt("p") : null;
                out.add(new Block(
                        Block.makeId(chapterId, ord),
                        chapterId, ord, type, text, null, page));
            }
            return out;
        } catch (IOException | JSONException e) {
            return new ArrayList<>();
        }
    }
}
