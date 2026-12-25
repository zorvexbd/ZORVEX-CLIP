package com.zorvex.zorvexclip.ui.about;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.SocialMediaModel;
import com.zorvex.zorvexclip.databinding.ItemSocialMediaBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * Reusable RecyclerView adapter displaying official social media, website, and support cards.
 */
public class SocialMediaAdapter extends RecyclerView.Adapter<SocialMediaAdapter.SocialViewHolder> {

    public interface OnSocialClickListener {
        void onSocialClick(SocialMediaModel item);
    }

    private final List<SocialMediaModel> items = new ArrayList<>();
    private final OnSocialClickListener listener;

    public SocialMediaAdapter(@NonNull OnSocialClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<SocialMediaModel> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public SocialViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSocialMediaBinding binding = ItemSocialMediaBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new SocialViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull SocialViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class SocialViewHolder extends RecyclerView.ViewHolder {
        private final ItemSocialMediaBinding binding;

        SocialViewHolder(ItemSocialMediaBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(SocialMediaModel item) {
            Context ctx = itemView.getContext();
            binding.ivSocialIcon.setImageResource(item.getIconResId());
            binding.tvSocialName.setText(item.getName());
            binding.tvSocialDesc.setText(item.getDescription());

            if (item.isConfigured()) {
                binding.tvSocialUrl.setVisibility(View.VISIBLE);
                binding.tvSocialUrl.setText(item.getTargetValue());
                binding.btnSocialOpen.setText(R.string.action_open);
                binding.btnSocialOpen.setAlpha(1f);
                binding.ivExternalIndicator.setVisibility(View.VISIBLE);
            } else {
                binding.tvSocialUrl.setVisibility(View.VISIBLE);
                binding.tvSocialUrl.setText(R.string.social_coming_soon);
                binding.btnSocialOpen.setText(R.string.social_status_pending);
                binding.btnSocialOpen.setAlpha(0.65f);
                binding.ivExternalIndicator.setVisibility(View.GONE);
            }

            View.OnClickListener clickListener = v -> listener.onSocialClick(item);
            itemView.setOnClickListener(clickListener);
            binding.btnSocialOpen.setOnClickListener(clickListener);
        }
    }
}
