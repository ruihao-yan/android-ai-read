package reading.runyan.feature.reader;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import reading.runyan.R;
import reading.runyan.domain.model.Block;

/**
 * Minimal placeholder used by Task 3 to verify import + chapter loading wiring.
 * Replaced by a BlockType-aware adapter in Task 4.
 */
public final class SimpleBlockAdapter extends RecyclerView.Adapter<SimpleBlockAdapter.VH> {

    private final List<Block> data = new ArrayList<>();

    public void submit(List<Block> blocks) {
        data.clear();
        if (blocks != null) data.addAll(blocks);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_block_text, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Block b = data.get(position);
        String prefix;
        if (b.type == Block.BlockType.HEADING_1) prefix = "# ";
        else if (b.type == Block.BlockType.HEADING_2) prefix = "## ";
        else if (b.type == Block.BlockType.HEADING_3) prefix = "### ";
        else if (b.type == Block.BlockType.LIST_ITEM) prefix = "• ";
        else if (b.type == Block.BlockType.QUOTE) prefix = "“ ";
        else if (b.type == Block.BlockType.CODE) prefix = "[code] ";
        else if (b.type == Block.BlockType.IMAGE_REF) prefix = "[image] ";
        else prefix = "";
        holder.text.setText(prefix + b.text);
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static final class VH extends RecyclerView.ViewHolder {
        final TextView text;
        VH(@NonNull View itemView) {
            super(itemView);
            text = itemView.findViewById(R.id.block_text);
        }
    }
}
