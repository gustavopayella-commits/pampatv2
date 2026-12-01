package com.pampatv.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.graphics.Color;
import android.view.Gravity;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;
import java.util.ArrayList;

public class VlcPlayerActivity extends Activity {
    private LibVLC libVLC;
    private MediaPlayer mediaPlayer;
    private VLCVideoLayout videoLayout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN |
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        videoLayout = new VLCVideoLayout(this);
        root.addView(videoLayout, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));

        TextView close = new TextView(this);
        close.setText("✕  CERRAR VLC");
        close.setTextColor(Color.WHITE);
        close.setTextSize(14);
        close.setGravity(Gravity.CENTER);
        close.setPadding(28, 18, 28, 18);
        close.setBackgroundColor(0xAA222222);
        FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP | Gravity.END
        );
        closeParams.setMargins(0, 32, 20, 0);
        root.addView(close, closeParams);
        close.setOnClickListener(v -> finish());
        setContentView(root);

        String url = getIntent().getStringExtra("url");
        if (url == null || url.trim().isEmpty()) {
            finish();
            return;
        }

        ArrayList<String> options = new ArrayList<>();
        options.add("--no-video-title-show");
        options.add("--network-caching=1800");
        options.add("--live-caching=1800");
        libVLC = new LibVLC(this, options);
        mediaPlayer = new MediaPlayer(libVLC);
        mediaPlayer.attachViews(videoLayout, null, false, false);

        Media media = new Media(libVLC, android.net.Uri.parse(url));
        media.setHWDecoderEnabled(true, false);
        media.addOption(":network-caching=1800");
        media.addOption(":http-reconnect");
        String userAgent = getIntent().getStringExtra("userAgent");
        String referrer = getIntent().getStringExtra("referrer");
        if (userAgent != null && !userAgent.isEmpty()) {
            media.addOption(":http-user-agent=" + userAgent);
        }
        if (referrer != null && !referrer.isEmpty()) {
            media.addOption(":http-referrer=" + referrer);
        }
        mediaPlayer.setMedia(media);
        media.release();
        mediaPlayer.play();
    }

    @Override
    protected void onStop() {
        super.onStop();
        releasePlayer();
    }

    @Override
    protected void onDestroy() {
        releasePlayer();
        super.onDestroy();
    }

    private void releasePlayer() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer.stop();
                mediaPlayer.detachViews();
                mediaPlayer.release();
            } catch (Exception ignored) { }
            mediaPlayer = null;
        }
        if (libVLC != null) {
            try { libVLC.release(); } catch (Exception ignored) { }
            libVLC = null;
        }
    }
}