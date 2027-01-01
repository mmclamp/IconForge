package com.mmclamp.iconforge.template;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 申请适配底部弹窗：勾选未适配应用后回调发起邮件申请。
 * 模板零依赖，用 Dialog + 框架 View 模拟 BottomSheet：
 * 窗口形态（透明底 + 压暗遮罩 + 上滑/下滑动画）在 SheetDialog 主题，
 * 圆角容器与内容在此按明暗着色组装。
 */
final class RequestSheet {

    interface Listener {
        /** 确认申请；selected 每项为 [应用名, 包名]。 */
        void onConfirm(List<String[]> selected);
    }

    private RequestSheet() {}

    static void show(final AboutActivity host, final List<String[]> apps, final Listener listener) {
        final Dialog dialog = new Dialog(host, R.style.SheetDialog);
        Context c = host;
        int hpad = Ui.dp(c, 20);

        // 圆角容器：顶部圆角、底部直角贴屏幕下缘
        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        float r = Ui.dp(c, 24);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Ui.tile(c));
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        panel.setBackground(bg);
        panel.setPadding(hpad, Ui.dp(c, 10), hpad, Ui.dp(c, 20));

        // 顶部抓握条
        View grabber = new View(c);
        GradientDrawable gb = new GradientDrawable();
        gb.setColor(Ui.line(c));
        gb.setCornerRadius(Ui.dp(c, 2));
        grabber.setBackground(gb);
        LinearLayout grabberRow = new LinearLayout(c);
        grabberRow.setGravity(Gravity.CENTER);
        grabberRow.addView(grabber, new ViewGroup.LayoutParams(Ui.dp(c, 36), Ui.dp(c, 4)));
        panel.addView(grabberRow);

        TextView title = new TextView(c);
        title.setText("申请适配");
        title.setTextSize(18);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Ui.ink(c));
        title.setPadding(0, Ui.dp(c, 12), 0, 0);
        panel.addView(title);

        TextView sub = new TextView(c);
        sub.setText("勾选需要适配的应用（共 " + apps.size() + " 个）");
        sub.setTextSize(13);
        sub.setTextColor(Ui.muted(c));
        sub.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 10));
        panel.addView(sub);

        // 勾选列表：高度封顶 45% 屏高，超出部分列表内部滚动
        final ListView list = new ListView(c);
        list.setItemsCanFocus(false);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        list.setDivider(new ColorDrawable(Ui.line(c)));
        list.setDividerHeight(Ui.dp(c, 1));
        list.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return apps.size(); }
            @Override public String[] getItem(int i) { return apps.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public boolean hasStableIds() { return true; }
            @Override public View getView(int i, View convertView, ViewGroup parent) {
                CheckedTextView v = convertView == null
                        ? (CheckedTextView) LayoutInflater.from(c)
                                .inflate(R.layout.request_item, parent, false)
                        : (CheckedTextView) convertView;
                String[] a = apps.get(i);
                String text = a[0] + "\n" + a[1];
                // 应用名主文字色、包名弱化为次要色；勾选框统一强调色（明暗两态都可读）
                SpannableString ss = new SpannableString(text);
                ss.setSpan(new ForegroundColorSpan(Ui.ink(c)),
                        0, a[0].length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ss.setSpan(new ForegroundColorSpan(Ui.muted(c)),
                        a[0].length(), text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                v.setText(ss);
                v.setCheckMarkTintList(ColorStateList.valueOf(Ui.accent()));
                return v;
            }
        });
        int maxH = (int) (c.getResources().getDisplayMetrics().heightPixels * 0.45f);
        int listH = Math.min(maxH, apps.size() * Ui.dp(c, 54));
        panel.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, listH));

        final Button confirm = new Button(c);
        confirm.setText("申请适配");
        confirm.setTextColor(0xFFFFFFFF);
        confirm.setAllCaps(false);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Ui.accent());
        btnBg.setCornerRadius(Ui.dp(c, 16));
        confirm.setBackground(btnBg);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = Ui.dp(c, 16);
        panel.addView(confirm, bp);

        // 已选数实时回显在按钮上
        list.setOnItemClickListener((parent, view, position, id) ->
                confirm.setText("申请适配 · 已选 " + list.getCheckedItemCount()));
        confirm.setOnClickListener(v -> {
            ArrayList<String[]> selected = new ArrayList<>();
            for (int i = 0; i < apps.size(); i++) {
                if (list.isItemChecked(i)) selected.add(apps.get(i));
            }
            listener.onConfirm(selected);
            dialog.dismiss();
        });

        dialog.setContentView(panel);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
    }
}
