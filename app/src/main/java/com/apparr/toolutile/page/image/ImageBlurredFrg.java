package com.apparr.toolutile.page.image;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.apparr.toolutile.R;
import com.apparr.toolutile.databinding.FrgImageBlurredBinding;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import tools.library.utile.img.ImageBlurred;
import tools.library.utile.img.ImageUtile;

/**
 * Tab：图片模糊。
 * 对照原图和结果，演示直接模糊、缩小后模糊、View 截图模糊。
 * 两个位图方法在后台执行；blurViewSnapshot 按接口要求在主线程调用。
 * 不捕获处理异常、不以原图替换失败结果；只展示 null 和实际处理结果。
 */
public class ImageBlurredFrg extends Fragment {
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private FrgImageBlurredBinding binding;
    private ExecutorService worker;
    private Bitmap sourceBitmap;
    private int requestVersion;

    public ImageBlurredFrg() {
        super(R.layout.frg_image_blurred);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FrgImageBlurredBinding.bind(view);
        worker = Executors.newSingleThreadExecutor();
        bindChoices(binding.blurDemoSample, R.array.blur_demo_samples);
        bindChoices(binding.blurDemoOperation, R.array.blur_demo_operations);
        bindChoices(binding.blurDemoScale, R.array.blur_demo_scales);
        binding.blurDemoScale.setSelection(1);
        binding.blurDemoSample.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View selected, int position, long id) {
                showSample(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        binding.blurDemoOperation.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View selected, int position, long id) {
                binding.blurDemoScale.setVisibility(position == 1 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        binding.blurDemoRadius.addOnChangeListener((slider, value, fromUser) -> updateRadiusLabel());
        binding.blurDemoRun.setOnClickListener(button -> runBlur());
        updateRadiusLabel();
        showSample(binding.blurDemoSample.getSelectedItemPosition());
    }

    private void bindChoices(Spinner spinner, int entries) {
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(requireContext(),
                entries, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    /** 固定样本为 512px 正方形，复用现有头像素材，不读取网络或申请存储权限。 */
    private void showSample(int position) {
        int[] images = {R.drawable.avatar_1, R.drawable.avatar_2, R.drawable.avatar_3, R.drawable.avatar_4};
        Drawable drawable = requireContext().getDrawable(images[position]);
        sourceBitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
        sourceBitmap.setDensity(Bitmap.DENSITY_NONE);
        drawable.setBounds(0, 0, 512, 512);
        drawable.draw(new Canvas(sourceBitmap));
        binding.blurDemoSource.setImageBitmap(sourceBitmap);
        binding.blurDemoSourceInfo.setText(describeBitmap(sourceBitmap));
        binding.blurDemoOutput.setImageDrawable(null);
        binding.blurDemoOutputInfo.setText("");
        binding.blurDemoStatus.setText("");
        // 展示过的旧位图由系统回收，避免渲染线程仍引用时手动 recycle。
    }

    private void updateRadiusLabel() {
        binding.blurDemoRadiusLabel.setText(getString(R.string.blur_demo_radius_value,
                (int) binding.blurDemoRadius.getValue()));
    }

    private void runBlur() {
        int operation = binding.blurDemoOperation.getSelectedItemPosition();
        float radius = binding.blurDemoRadius.getValue();
        float[] scales = {0.125f, 0.25f, 0.5f, 1f};
        float scale = scales[binding.blurDemoScale.getSelectedItemPosition()];
        Context context = requireContext().getApplicationContext();
        int version = ++requestVersion;
        setBusy(true);
        binding.blurDemoStatus.setText(R.string.blur_demo_processing);

        switch (operation) {
            case 2: // 对应选项：View 截图模糊；必须在主线程调用，截图包含下方样本文字。
                long started = SystemClock.elapsedRealtime();
                Bitmap snapshot = ImageBlurred.blurViewSnapshot(context, binding.blurDemoSnapshot, radius);
                showResult(snapshot, "blurViewSnapshot(context, view, " + radius + "f)",
                        SystemClock.elapsedRealtime() - started);
                break;
            default: // 对应选项 0：直接模糊；选项 1：缩小后模糊，在后台线程区分调用。
                // 后台任务使用自己的源副本，不依赖页面视图，也不回收正在展示的原图。
                Bitmap input = sourceBitmap.copy(Bitmap.Config.ARGB_8888, false);
                if (input == null) {
                    showResult(null, "bitmap.copy(ARGB_8888, false)", 0);
                    return;
                }
                worker.execute(() -> {
                    Bitmap result = null;
                    long startTime = SystemClock.elapsedRealtime();
                    String call;
                    try {
                        switch (operation) {
                            case 1: // 对应选项：缩小后模糊。
                                result = ImageBlurred.blurBitmapWithScale(context, input, radius, scale);
                                call = String.format(Locale.US,
                                        "blurBitmapWithScale(context, bitmap, %.0ff, %sf)", radius, scale);
                                break;
                            default: // 对应选项 0：直接模糊。
                                result = ImageBlurred.blurBitmap(context, input, radius);
                                call = "blurBitmap(context, bitmap, " + radius + "f)";
                                break;
                        }
                    } finally {
                        // 只清理未作为结果返回的内部副本，处理异常直接向外传递。
                        if (result != input) {
                            input.recycle();
                        }
                    }
                    Bitmap completedBitmap = result;
                    long duration = SystemClock.elapsedRealtime() - startTime;
                    mainHandler.post(() -> {
                        if (binding == null || requestVersion != version) {
                            // 页面已经销毁或重建，不再展示旧结果。
                            if (completedBitmap != null) completedBitmap.recycle();
                            return;
                        }
                        showResult(completedBitmap, call, duration);
                    });
                });
                break;
        }
    }

    private void showResult(@Nullable Bitmap result, String call, long duration) {
        binding.blurDemoOutput.setImageBitmap(result);
        binding.blurDemoOutputInfo.setText(result == null ? "" : describeBitmap(result));
        binding.blurDemoStatus.setText(result == null
                ? getString(R.string.blur_demo_null, call)
                : getString(R.string.blur_demo_completed, call, duration));
        setBusy(false);
    }

    private String describeBitmap(Bitmap bitmap) {
        return getString(R.string.image_demo_metadata, bitmap.getWidth(), bitmap.getHeight(),
                ImageUtile.formatBitmapMemorySize(bitmap), ImageUtile.getBitmapConfigName(bitmap));
    }

    private void setBusy(boolean busy) {
        binding.blurDemoRun.setEnabled(!busy);
        binding.blurDemoOperation.setEnabled(!busy);
        binding.blurDemoSample.setEnabled(!busy);
        binding.blurDemoScale.setEnabled(!busy);
        binding.blurDemoRadius.setEnabled(!busy);
        binding.blurDemoProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        requestVersion++;
        worker.shutdownNow();
        binding.blurDemoSource.setImageDrawable(null);
        binding.blurDemoOutput.setImageDrawable(null);
        sourceBitmap = null;
        binding = null;
        super.onDestroyView();
    }
}
