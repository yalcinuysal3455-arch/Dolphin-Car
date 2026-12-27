package me.aap.fermata.ui.view;

import static android.content.ContentResolver.SCHEME_ANDROID_RESOURCE;
import static android.util.TypedValue.COMPLEX_UNIT_PX;
import static me.aap.utils.misc.MiscUtils.ifNull;
import static me.aap.utils.ui.UiUtils.toIntPx;

import android.content.Context;
import android.net.Uri;
import android.support.v4.media.MediaDescriptionCompat;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;

import com.google.android.material.textview.MaterialTextView;

import me.aap.fermata.R;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.media.service.FermataServiceUiBinder;

/**
 * Shows the artwork, title and subtitle of the current track. Used on wide screens only.
 */
public class NowPlayingView extends LinearLayout implements FermataServiceUiBinder.Listener {
	private final ImageView icon;
	private final TextView title;
	private final TextView subtitle;
	@Nullable
	private PlayableItem item;

	public NowPlayingView(Context ctx, AttributeSet attrs) {
		super(ctx, attrs);
		setOrientation(HORIZONTAL);
		setGravity(Gravity.CENTER_VERTICAL);
		int pad = toIntPx(ctx, 8);
		setPadding(pad, 0, pad, 0);

		icon = new AppCompatImageView(ctx, null, R.attr.appMediaItemStyle);
		icon.setBackgroundResource(R.drawable.icon_tile);
		icon.setClipToOutline(true);
		icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
		addView(icon);

		LinearLayout text = new LinearLayout(ctx);
		text.setOrientation(VERTICAL);
		text.setPadding(pad, 0, 0, 0);
		addView(text, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		title = addText(ctx, text, 1f);
		subtitle = addText(ctx, text, 0.7f);
	}

	private static TextView addText(Context ctx, LinearLayout parent, float alpha) {
		TextView t = new MaterialTextView(ctx);
		t.setSingleLine(true);
		t.setEllipsize(TextUtils.TruncateAt.END);
		t.setTextAppearance(R.style.AppTheme_ControlPanelTextAppearance);
		t.setAlpha(alpha);
		parent.addView(t);
		return t;
	}

	void setSize(int iconSize, float textSize) {
		icon.setLayoutParams(new LayoutParams(iconSize, iconSize));
		title.setTextSize(COMPLEX_UNIT_PX, textSize);
		subtitle.setTextSize(COMPLEX_UNIT_PX, textSize * 0.8f);
	}

	@Override
	public void onPlayableChanged(PlayableItem oldItem, PlayableItem newItem) {
		update(newItem);
	}

	@Override
	public void onDurationChanged(PlayableItem i) {
		update(i);
	}

	void update(@Nullable PlayableItem i) {
		item = i;
		if (i == null) {
			title.setText("");
			subtitle.setText("");
			setDefaultIcon(R.drawable.audiotrack);
			return;
		}

		title.setText(i.getName());
		setDefaultIcon(i.getIcon());
		i.getMediaDescription().main().onSuccess(md -> {
			if (item == i) update(i, md);
		});
	}

	private void update(PlayableItem i, MediaDescriptionCompat md) {
		title.setText(ifNull(md.getTitle(), i::getName));
		subtitle.setText(md.getSubtitle());
		subtitle.setVisibility(TextUtils.isEmpty(md.getSubtitle()) ? GONE : VISIBLE);
		Uri uri = md.getIconUri();
		if ((uri == null) || SCHEME_ANDROID_RESOURCE.equals(uri.getScheme())) return;
		i.getLib().getBitmap(uri.toString(), true, true).main().onSuccess(bm -> {
			if ((item != i) || (bm == null)) return;
			icon.setPadding(0, 0, 0, 0);
			icon.setImageTintList(null);
			icon.setImageBitmap(bm);
		});
	}

	private void setDefaultIcon(int res) {
		int pad = toIntPx(getContext(), 8);
		icon.setPadding(pad, pad, pad, pad);
		icon.setImageTintList(getContext().getColorStateList(R.color.media_item_tint));
		icon.setImageResource(res);
	}
}
