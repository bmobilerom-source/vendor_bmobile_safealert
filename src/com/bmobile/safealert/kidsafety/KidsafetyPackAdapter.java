package com.bmobile.safealert.kidsafety;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.bmobile.safealert.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Everaid KnowledgeBox-style grid adapter — titles/CTAs shown verbatim. */
public final class KidsafetyPackAdapter extends BaseAdapter {
    private final Context mContext;
    private final LayoutInflater mInflater;
    private final List<KidsafetyPack> mPacks = new ArrayList<>();

    public KidsafetyPackAdapter(Context context) {
        mContext = context;
        mInflater = LayoutInflater.from(context);
    }

    public void setPacks(List<KidsafetyPack> packs) {
        mPacks.clear();
        if (packs != null) {
            mPacks.addAll(packs);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return mPacks.size();
    }

    @Override
    public KidsafetyPack getItem(int position) {
        return mPacks.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = mInflater.inflate(R.layout.kidsafety_pack_row, parent, false);
        }
        KidsafetyPack pack = mPacks.get(position);
        TextView title = view.findViewById(R.id.kidsafety_pack_title);
        TextView summary = view.findViewById(R.id.kidsafety_pack_summary);
        TextView urgency = view.findViewById(R.id.kidsafety_pack_urgency);
        TextView eta = view.findViewById(R.id.kidsafety_pack_eta);
        TextView cta = view.findViewById(R.id.kidsafety_pack_cta);
        View dot = view.findViewById(R.id.kidsafety_pack_dot);

        title.setText(pack.title);
        summary.setText(pack.oneLiner);
        summary.setVisibility(pack.oneLiner.isEmpty() ? View.GONE : View.VISIBLE);

        String urgencyLabel = pack.urgency.isEmpty()
                ? "INFO" : pack.urgency.toUpperCase(Locale.US);
        urgency.setText(urgencyLabel);
        urgency.setTextColor(urgencyColor(urgencyLabel));

        cta.setText(pack.cta.isEmpty()
                ? mContext.getString(R.string.kidsafety_chat_start)
                : pack.cta);

        if (pack.etaMin > 0 && !pack.isPdfGuide()) {
            eta.setVisibility(View.VISIBLE);
            eta.setText(mContext.getString(R.string.kidsafety_eta_min, pack.etaMin));
        } else if (pack.isPdfGuide()) {
            eta.setVisibility(View.VISIBLE);
            eta.setText(R.string.kidsafety_pdf_badge);
        } else {
            eta.setVisibility(View.GONE);
        }

        GradientDrawable oval = new GradientDrawable();
        oval.setShape(GradientDrawable.OVAL);
        oval.setColor(umbrellaColor(pack.umbrella));
        dot.setBackground(oval);
        return view;
    }

    private int urgencyColor(String urgency) {
        if ("EMERGENCY".equals(urgency)) {
            return ContextCompat.getColor(mContext, R.color.kidsafety_urgency_emergency);
        }
        if ("WARNING".equals(urgency)) {
            return ContextCompat.getColor(mContext, R.color.kidsafety_urgency_warning);
        }
        return ContextCompat.getColor(mContext, R.color.kidsafety_urgency_info);
    }

    private int umbrellaColor(String umbrella) {
        if ("SURVIVE".equalsIgnoreCase(umbrella)) {
            return ContextCompat.getColor(mContext, R.color.kidsafety_survive);
        }
        if ("FIX".equalsIgnoreCase(umbrella)) {
            return ContextCompat.getColor(mContext, R.color.kidsafety_fix);
        }
        if ("SPEAK".equalsIgnoreCase(umbrella)) {
            return ContextCompat.getColor(mContext, R.color.kidsafety_speak);
        }
        return ContextCompat.getColor(mContext, R.color.kidsafety_health);
    }
}
