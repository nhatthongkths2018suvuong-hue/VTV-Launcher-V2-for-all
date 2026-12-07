package com.vtv.grid;

import android.content.Context;
import android.content.Intent;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Mọi thứ liên quan đến TV Input Framework (chỉ có từ Android 5.0 / API 21) gom vào đây.
 * MainActivity chỉ gọi lớp này khi SDK_INT >= 21 để máy Android cũ (4.4...) không bao giờ nạp các lớp android.media.tv.
 */
final class TvHelper {

    private TvHelper() {
    }

    static String getInputs(Context ctx) {
        JSONArray arr = new JSONArray();
        try {
            TvInputManager tm = (TvInputManager) ctx.getSystemService(Context.TV_INPUT_SERVICE);
            if (tm == null) return "[]";
            List<TvInputInfo> all = tm.getTvInputList();
            final ArrayList<JSONObject> items = new ArrayList<JSONObject>();
            if (all != null) {
                for (int i = 0; i < all.size(); i++) {
                    TvInputInfo info = all.get(i);
                    try {
                        if (!info.isPassthroughInput()) continue; // chỉ lấy cổng vào, bỏ dò kênh/ứng dụng TV
                        CharSequence custom = info.loadCustomLabel(ctx);
                        CharSequence std = info.loadLabel(ctx);
                        String name = (custom != null && custom.toString().trim().length() > 0) ? custom.toString().trim()
                                : (std != null ? std.toString().trim() : "");
                        if (name.length() == 0) name = info.getId();
                        int state = -1;
                        if (Build.VERSION.SDK_INT >= 23) {
                            try {
                                state = tm.getInputState(info.getId());
                                if (state == TvInputManager.INPUT_STATE_CONNECTED) state = 2;
                                else if (state == TvInputManager.INPUT_STATE_CONNECTED_STANDBY) state = 1;
                                else state = 0;
                            } catch (Throwable t) {
                                state = -1;
                            }
                        }
                        items.add(new JSONObject()
                                .put("id", info.getId())
                                .put("label", name)
                                .put("state", state));
                    } catch (Throwable ignored) {
                    }
                }
            }
            // Xếp ổn định: có tín hiệu -> đang chờ -> không rõ -> chưa có tín hiệu
            Collections.sort(items, new Comparator<JSONObject>() {
                private int rank(JSONObject o) {
                    int st = o.optInt("state", -1);
                    return st == 2 ? 0 : (st == 1 ? 1 : (st == -1 ? 2 : 3));
                }

                @Override
                public int compare(JSONObject a, JSONObject b) {
                    return rank(a) - rank(b);
                }
            });
            for (int i = 0; i < items.size(); i++) arr.put(items.get(i));
        } catch (Throwable t) {
            return "[]";
        }
        return arr.toString();
    }

    /** Nhờ ứng dụng TV của hệ thống chuyển cổng vào. Trả về true nếu đã gửi được lệnh. */
    static boolean openPassthrough(Context ctx, String inputId) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(inputId));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
