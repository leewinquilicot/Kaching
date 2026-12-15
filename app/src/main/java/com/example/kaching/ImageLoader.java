package com.example.kaching;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;

import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public final class ImageLoader {
    private ImageLoader() {}

    private static final int MAX_CACHE_BYTES = 30 * 1024 * 1024;
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build();

    private static class BadgeHolder {
        MaterialCardView card;
        ImageView image;
    }

    public static void bind(final TextView badge, final String url) {
        if (badge == null || !(badge.getParent() instanceof ViewGroup)) return;

        final ViewGroup parent = (ViewGroup) badge.getParent();
        BadgeHolder holder;

        if (parent.getTag() instanceof BadgeHolder) {
            holder = (BadgeHolder) parent.getTag();
        } else {
            ViewGroup.LayoutParams origLp = badge.getLayoutParams();
            int index = parent.indexOfChild(badge);
            parent.removeView(badge);

            FrameLayout wrapper = new FrameLayout(badge.getContext());
            wrapper.setLayoutParams(origLp);

            MaterialCardView card = new MaterialCardView(badge.getContext());
            card.setRadius(dp(8));
            card.setCardElevation(0);
            card.setVisibility(View.GONE);
            FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            card.setLayoutParams(cardLp);

            ImageView image = new ImageView(badge.getContext());
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            card.addView(image);

            wrapper.addView(card);

            FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            badge.setLayoutParams(badgeLp);
            badge.setGravity(Gravity.CENTER);
            wrapper.addView(badge);

            parent.addView(wrapper, index);

            holder = new BadgeHolder();
            holder.card = card;
            holder.image = image;
            wrapper.setTag(holder);
        }

        final BadgeHolder h = holder;
        if (url == null || url.trim().isEmpty()) {
            h.card.setVisibility(View.GONE);
            h.image.setTag(null);
            h.image.setImageDrawable(null);
            badge.setVisibility(View.VISIBLE);
            return;
        }

        final String cleanUrl = url.trim();
        h.image.setTag(cleanUrl);

        Bitmap cached = CACHE.get(cleanUrl);
        if (cached != null) {
            h.image.setImageBitmap(cached);
            h.card.setVisibility(View.VISIBLE);
            badge.setVisibility(View.INVISIBLE);
            return;
        }

        EXECUTOR.execute(() -> {
            Bitmap bitmap = download(cleanUrl);
            if (bitmap != null) CACHE.put(cleanUrl, bitmap);
            MAIN.post(() -> {
                if (h.image.getTag() == null || !cleanUrl.equals(h.image.getTag())) return;
                if (bitmap != null) {
                    h.image.setImageBitmap(bitmap);
                    h.card.setVisibility(View.VISIBLE);
                    badge.setVisibility(View.INVISIBLE);
                } else {
                    h.card.setVisibility(View.GONE);
                    badge.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    public static void load(final ImageView imageView, final String url) {
        if (imageView == null) return;
        if (url == null || url.trim().isEmpty()) {
            imageView.setTag(null);
            imageView.setImageDrawable(null);
            return;
        }

        final String cleanUrl = url.trim();
        imageView.setTag(cleanUrl);

        Bitmap cached = CACHE.get(cleanUrl);
        if (cached != null) {
            imageView.setImageBitmap(cached);
            return;
        }

        EXECUTOR.execute(() -> {
            Bitmap bitmap = download(cleanUrl);
            if (bitmap != null) CACHE.put(cleanUrl, bitmap);
            MAIN.post(() -> {
                if (cleanUrl.equals(imageView.getTag()) && bitmap != null) {
                    imageView.setImageBitmap(bitmap);
                }
            });
        });
    }

    private static Bitmap download(String url) {
        try (Response response = CLIENT.newCall(new Request.Builder().url(url).build()).execute()) {
            if (!response.isSuccessful() || response.body() == null) return null;
            try (InputStream is = response.body().byteStream()) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 2;
                return BitmapFactory.decodeStream(is, null, opts);
            }
        } catch (Exception e) {
            return null;
        }
    }

    private static int dp(int v) {
        return Math.round(v * Resources.getSystem().getDisplayMetrics().density);
    }
}