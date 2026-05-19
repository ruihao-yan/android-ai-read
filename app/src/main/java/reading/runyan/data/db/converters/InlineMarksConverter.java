package reading.runyan.data.db.converters;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import reading.runyan.domain.model.Mark;

/**
 * Pure utility (not a {@link androidx.room.TypeConverter}) since BlockEntity stores
 * the JSON column directly. Importers and Repositories use these helpers.
 */
public final class InlineMarksConverter {

    private InlineMarksConverter() {}

    @Nullable
    public static String toJson(@Nullable List<Mark> marks) {
        if (marks == null || marks.isEmpty()) return null;
        JSONArray arr = new JSONArray();
        for (Mark m : marks) {
            JSONObject obj = new JSONObject();
            try {
                obj.put("s", m.start);
                obj.put("e", m.end);
                obj.put("t", m.type.name());
                if (m.href != null) obj.put("h", m.href);
            } catch (JSONException ignored) {
                // never thrown for primitive puts
            }
            arr.put(obj);
        }
        return arr.toString();
    }

    public static List<Mark> fromJson(@Nullable String json) {
        if (json == null || json.isEmpty()) return new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(json);
            List<Mark> out = new ArrayList<>(arr.length());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                int start = obj.getInt("s");
                int end = obj.getInt("e");
                Mark.MarkType type = Mark.MarkType.valueOf(obj.getString("t"));
                String href = obj.has("h") ? obj.getString("h") : null;
                out.add(new Mark(start, end, type, href));
            }
            return out;
        } catch (JSONException | IllegalArgumentException e) {
            return new ArrayList<>();
        }
    }
}
