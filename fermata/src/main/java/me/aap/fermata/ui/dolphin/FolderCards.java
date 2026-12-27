package me.aap.fermata.ui.dolphin;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

import me.aap.fermata.R;
import me.aap.fermata.media.lib.MediaLib.Item;
import me.aap.fermata.ui.activity.MainActivityDelegate;

/**
 * Kök medya klasörü ekranının modern kart görünümü (Mola Plus ilhamı). Kullanıcının eklediği
 * klasörler (Film/Dizi/MP3/MP4 ...) büyük kartlar olarak; üstte küçük sabit "Ana ekran" ve
 * "Düzenle" kartları. Düzenle kipinde her kartta sil rozeti + "Klasör ekle" kartı görünür.
 * Tüm görünüm {@link Kit} ile, seçili Dolphin temasının renklerinde çizilir.
 */
public final class FolderCards {

	public interface Callbacks {
		void onOpen(Item folder);

		void onDelete(int position);

		void onHome();

		void onAdd();

		void onToggleEdit();
	}

	private FolderCards() {}

	public static View build(MainActivityDelegate a, List<Item> folders, boolean editMode,
													 Callbacks cb) {
		Context ctx = a.getContext();
		DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
		// Geniş/kısa araç ekranlarında birim küçülsün ki kartlar/yazılar ekrana sığsın (telefonda w/400).
		boolean wide = dm.widthPixels >= dm.heightPixels * 1.2f;
		float unit = wide ? Math.min(dm.widthPixels / 820f, dm.heightPixels / 360f) : dm.widthPixels / 400f;
		unit = Math.max(unit, 1.3f);
		Kit k = new Kit(ctx, unit);
		int pad = k.px(18);
		int contentW = Math.max(k.px(200), dm.widthPixels - 2 * pad);
		int target = k.px(190);
		int span = Math.max(2, Math.min(wide ? 5 : 3, Math.round(contentW / (float) target)));
		// Kart yüksekliği genişliğine orantılı; ne devasa (araç) ne de uzun-ince (dikey telefon) olsun.
		int cardW = contentW / span - k.px(12);
		int cardH = Math.max(k.px(90), Math.min(k.px(132), Math.round(cardW * 0.82f)));

		ScrollView sv = new ScrollView(ctx);
		sv.setFillViewport(true);
		sv.setLayoutParams(new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));

		LinearLayout root = new LinearLayout(ctx);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setPadding(k.px(18), k.px(14), k.px(18), k.px(18));
		sv.addView(root, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

		// Üst sıra: küçük sabit kartlar
		LinearLayout top = new LinearLayout(ctx);
		top.setOrientation(LinearLayout.HORIZONTAL);
		top.addView(pill(k, R.drawable.dd_home, ctx.getString(R.string.dd_home), false, v -> cb.onHome()),
				pillLp(k, true));
		top.addView(pill(k, editMode ? R.drawable.dd_check : R.drawable.edit,
						ctx.getString(editMode ? R.string.dd_done : R.string.edit), editMode,
						v -> cb.onToggleEdit()),
				pillLp(k, false));
		root.addView(top, new LinearLayout.LayoutParams(MATCH_PARENT, k.px(50)));

		// Başlık
		TextView title = k.text(18, Kit.TEXT, true);
		title.setText(R.string.dd_my_folders);
		LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		tlp.setMargins(k.px(4), k.px(18), 0, k.px(10));
		root.addView(title, tlp);

		boolean empty = (folders == null) || folders.isEmpty();
		if (empty && !editMode) {
			TextView hint = k.text(14, Kit.DIM, false);
			hint.setSingleLine(false);
			hint.setText(R.string.dd_no_folders);
			LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
			hlp.setMargins(k.px(4), k.px(6), 0, k.px(14));
			root.addView(hint, hlp);
		}

		// Kart ızgarası
		int count = (folders == null) ? 0 : folders.size();
		int total = count + (editMode ? 1 : 0); // + "Klasör ekle" kartı
		LinearLayout rowView = null;
		for (int pos = 0; pos < total; pos++) {
			if (pos % span == 0) {
				rowView = new LinearLayout(ctx);
				rowView.setOrientation(LinearLayout.HORIZONTAL);
				LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH_PARENT, cardH);
				rlp.setMargins(0, 0, 0, k.px(12));
				root.addView(rowView, rlp);
			}
			View card;
			if (pos < count) {
				Item folder = folders.get(pos);
				card = folderCard(k, folder, pos, editMode, cb);
			} else {
				card = addCard(k, cb);
			}
			LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1f);
			clp.setMargins(k.px(6), 0, k.px(6), 0);
			rowView.addView(card, clp);
		}
		// Son satırdaki boşlukları doldur (eşit genişlik için)
		if (rowView != null) {
			int rem = total % span;
			if (rem != 0) {
				for (int i = rem; i < span; i++) {
					View spacer = new View(ctx);
					LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1f);
					clp.setMargins(k.px(6), 0, k.px(6), 0);
					rowView.addView(spacer, clp);
				}
			}
		}

		return sv;
	}

	private static LinearLayout.LayoutParams pillLp(Kit k, boolean first) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1f);
		lp.setMargins(first ? 0 : k.px(6), 0, first ? k.px(6) : 0, 0);
		return lp;
	}

	/** Üstteki küçük sabit kart (Ana ekran / Düzenle). */
	private static View pill(Kit k, int icon, CharSequence label, boolean active,
													 View.OnClickListener click) {
		LinearLayout c = new LinearLayout(k.ctx);
		c.setOrientation(LinearLayout.HORIZONTAL);
		c.setGravity(Gravity.CENTER);
		k.clickable(c, active ? Kit.alpha(Kit.CYAN, 0x33) : Kit.GLASS, 16, click);
		int tint = active ? Kit.CYAN : Kit.TEXT;
		ImageView i = k.icon(icon, tint, 0);
		c.addView(i, new LinearLayout.LayoutParams(k.px(22), k.px(22)));
		TextView t = k.text(14, tint, true);
		t.setText(label);
		t.setPadding(k.px(8), 0, 0, 0);
		c.addView(t, new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
		return c;
	}

	/** Büyük klasör kartı; düzenleme kipinde sil rozeti. */
	private static View folderCard(Kit k, Item folder, int pos, boolean editMode, Callbacks cb) {
		FrameLayout wrap = new FrameLayout(k.ctx);

		LinearLayout c = new LinearLayout(k.ctx);
		c.setOrientation(LinearLayout.VERTICAL);
		c.setGravity(Gravity.CENTER);
		k.clickable(c, Kit.TILE, 20, v -> {
			if (editMode) cb.onDelete(pos);
			else cb.onOpen(folder);
		});
		ImageView icon = k.icon(folder.getIcon(), Kit.CYAN, 0);
		icon.setBackground(k.glass(16));
		LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(k.px(52), k.px(52));
		icon.setPadding(k.px(12), k.px(12), k.px(12), k.px(12));
		c.addView(icon, ilp);
		TextView t = k.text(14, Kit.TEXT, true);
		t.setGravity(Gravity.CENTER);
		t.setText(folder.getName());
		LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		tlp.setMargins(k.px(6), k.px(8), k.px(6), 0);
		c.addView(t, tlp);
		wrap.addView(c, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));

		if (editMode) {
			ImageView del = k.icon(R.drawable.dd_close, 0xFFFFFFFF, 0);
			del.setBackground(circle(Kit.CORAL));
			del.setPadding(k.px(6), k.px(6), k.px(6), k.px(6));
			FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(k.px(30), k.px(30));
			dlp.gravity = Gravity.END | Gravity.TOP;
			dlp.setMargins(0, k.px(6), k.px(6), 0);
			del.setOnClickListener(v -> cb.onDelete(pos));
			wrap.addView(del, dlp);
		}
		return wrap;
	}

	/** "Klasör ekle" kartı (düzenleme kipinde). */
	private static View addCard(Kit k, Callbacks cb) {
		LinearLayout c = new LinearLayout(k.ctx);
		c.setOrientation(LinearLayout.VERTICAL);
		c.setGravity(Gravity.CENTER);
		k.clickable(c, Kit.alpha(Kit.CYAN, 0x22), 20, v -> cb.onAdd());
		ImageView icon = k.icon(R.drawable.add_folder, Kit.CYAN, 0);
		c.addView(icon, new LinearLayout.LayoutParams(k.px(44), k.px(44)));
		TextView t = k.text(13, Kit.CYAN, true);
		t.setGravity(Gravity.CENTER);
		t.setText(R.string.dd_add_folder);
		LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		tlp.setMargins(k.px(6), k.px(6), k.px(6), 0);
		c.addView(t, tlp);
		return c;
	}

	private static android.graphics.drawable.Drawable circle(int color) {
		android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
		d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
		d.setColor(ColorStateList.valueOf(color));
		return d;
	}
}
