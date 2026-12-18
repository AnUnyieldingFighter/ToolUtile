package com.apparr.toolutile.page.image;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.apparr.toolutile.R;
import com.apparr.toolutile.databinding.FrgImageUtileBinding;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import tools.library.utile.img.ImageUtile;

/**
 * Tab：图片工具。
 * ImageUtile 用例：选择原图和方法，调整参数，对照结果及尺寸、内存、像素配置。
 * 默认把现有头像素材绘制为 960px × 1600px 的 PNG，保证无需选图也能演示文件读取及采样。
 * 每次处理都读取原始 PNG，不在上一张结果上叠加；方法调用集中在 executeOperation。
 */
public class ImageUtileFrg extends Fragment {
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private FrgImageUtileBinding binding;
    private ExecutorService worker;
    private File sourceFile;
    private boolean sourceReady;
    private int requestVersion;

    // 系统图片选择器授予本次读取权限，不申请整个相册或存储目录的访问权限。
    private final ActivityResultLauncher<String> pickImage = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && binding != null) {
                    loadSource(uri);
                }
            });

    public ImageUtileFrg() {
        super(R.layout.frg_image_utile);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FrgImageUtileBinding.bind(view);
        worker = Executors.newSingleThreadExecutor();
        // 每次创建视图使用独立目录，避免旧任务与新页面写入同一个文件。
        File directory = new File(requireContext().getCacheDir(), "image_utile_demo/" + UUID.randomUUID());
        sourceFile = new File(directory, "source.png");
        bindChoices(binding.imageDemoOperation, R.array.image_demo_operations);
        bindChoices(binding.imageDemoSample, R.array.image_demo_samples);
        bindChoices(binding.imageDemoConfig, R.array.image_demo_configs);
        binding.imageDemoSample.setSelection(1);
        binding.imageDemoOperation.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View selected, int position, long id) {
                showParameters(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        binding.imageDemoCorner.addOnChangeListener((slider, value, fromUser) ->
                binding.imageDemoCornerLabel.setText(getString(R.string.image_demo_corner_value, (int) value)));
        binding.imageDemoCornerLabel.setText(getString(R.string.image_demo_corner_value,
                (int) binding.imageDemoCorner.getValue()));
        binding.imageDemoPick.setTooltipText(getString(R.string.image_demo_pick));
        binding.imageDemoReset.setTooltipText(getString(R.string.image_demo_reset));
        binding.imageDemoPick.setOnClickListener(button -> pickImage.launch("image/*"));
        binding.imageDemoReset.setOnClickListener(button -> loadSource(null));
        binding.imageDemoRun.setOnClickListener(button -> runOperation());
        showParameters(binding.imageDemoOperation.getSelectedItemPosition());
        loadSource(null);
    }

    private void bindChoices(Spinner spinner, int choices) {
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(requireContext(), choices,
                android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private void showParameters(int operation) {
        binding.imageDemoWidthField.setVisibility(needsWidth(operation) ? View.VISIBLE : View.GONE);
        binding.imageDemoHeightField.setVisibility(needsHeight(operation) ? View.VISIBLE : View.GONE);
        binding.imageDemoAngleField.setVisibility(operation == 7 ? View.VISIBLE : View.GONE);
        binding.imageDemoSizeField.setVisibility(operation == 11 ? View.VISIBLE : View.GONE);
        binding.imageDemoCornerField.setVisibility(operation == 12 ? View.VISIBLE : View.GONE);
        binding.imageDemoSample.setVisibility(operation == 1 ? View.VISIBLE : View.GONE);
        binding.imageDemoConfig.setVisibility(operation == 14 ? View.VISIBLE : View.GONE);
        binding.imageDemoWidthField.setError(null);
        binding.imageDemoHeightField.setError(null);
        binding.imageDemoAngleField.setError(null);
        binding.imageDemoSizeField.setError(null);
    }

    private boolean needsWidth(int operation) {
        return operation == 2 || operation == 3 || operation == 4 || operation == 9;
    }

    private boolean needsHeight(int operation) {
        return operation == 2 || operation == 9;
    }

    /** 准备真实本地 PNG，之后所有读取方法都使用它的完整路径。 */
    private void loadSource(@Nullable Uri uri) {
        Context context = requireContext().getApplicationContext();
        File inputFile = sourceFile;
        submit(() -> {
            Bitmap bitmap = uri == null ? createSample(context) : readSelectedImage(context, uri);
            if (bitmap == null) {
                // 选择的文件无法解码，保留原来可用的图片。
                return new DemoResult(null, context.getString(R.string.image_demo_failed,
                        context.getString(R.string.image_demo_null)));
            }
            try {
                Files.createDirectories(inputFile.getParentFile().toPath());
                byte[] pngBytes = ImageUtile.bitmapToPngBytes(bitmap);
                if (pngBytes == null) {
                    bitmap.recycle();
                    return new DemoResult(null, context.getString(R.string.image_demo_failed, "PNG"));
                }
                File pendingFile = new File(inputFile.getParentFile(), "source-pending.png");
                try (FileOutputStream output = new FileOutputStream(pendingFile)) {
                    output.write(pngBytes);
                }
                // 编码和写入都成功后才替换源文件，失败时原来的演示图片仍然可用。
                Files.move(pendingFile.toPath(), inputFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                return new DemoResult(bitmap, context.getString(R.string.image_demo_ready,
                        inputFile.getAbsolutePath(), pngBytes.length));
            } catch (IOException | RuntimeException exception) {
                bitmap.recycle();
                return new DemoResult(null, context.getString(R.string.image_demo_failed,
                        exception.getClass().getSimpleName()));
            }
        }, true);
    }

    /** 使用现有视觉素材生成默认样本，保留透明空隙，方便对照圆角与 RGB_565 的透明度变化。 */
    private Bitmap createSample(Context context) {
        Bitmap bitmap = Bitmap.createBitmap(960, 1600, Bitmap.Config.ARGB_8888);
        bitmap.setDensity(Bitmap.DENSITY_NONE);
        Canvas canvas = new Canvas(bitmap);
        int[] avatars = {R.drawable.avatar_1, R.drawable.avatar_2, R.drawable.avatar_3, R.drawable.avatar_4};
        for (int index = 0; index < avatars.length; index++) {
            Drawable avatar = context.getDrawable(avatars[index]);
            if (avatar != null) {
                int left = index % 2 * 480 + 40;
                int top = index / 2 * 800 + 200;
                avatar.setBounds(left, top, left + 400, top + 400);
                avatar.draw(canvas);
            }
        }
        return bitmap;
    }

    /** 导入图片时限制两边不超过 1600px，避免相册大图直接占用过多内存。 */
    private Bitmap readSelectedImage(Context context, Uri uri) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return null;
            }
            BitmapFactory.decodeStream(input, null, options);
        }
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            return null;
        }
        options.inSampleSize = 1;
        while (options.outWidth / options.inSampleSize > 1600
                || options.outHeight / options.inSampleSize > 1600) {
            options.inSampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            return input == null ? null : BitmapFactory.decodeStream(input, null, options);
        }
    }

    /** 在主线程读取参数并校验，再把不可变的参数快照传给后台任务。 */
    private void runOperation() {
        int operation = binding.imageDemoOperation.getSelectedItemPosition();
        Integer width = needsWidth(operation) ? readNumber(binding.imageDemoWidthField, 1, 2048) : Integer.valueOf(480);
        Integer height = needsHeight(operation) ? readNumber(binding.imageDemoHeightField, 1, 2048) : Integer.valueOf(800);
        Integer angle = operation == 7 ? readNumber(binding.imageDemoAngleField, -360, 360) : Integer.valueOf(90);
        Integer targetSize = operation == 11 ? readNumber(binding.imageDemoSizeField, 1, 2048) : Integer.valueOf(10);
        if (width == null || height == null || angle == null || targetSize == null) {
            return;
        }
        int sampleSize = 1 << binding.imageDemoSample.getSelectedItemPosition();
        float corner = binding.imageDemoCorner.getValue();
        Bitmap.Config[] configs = {Bitmap.Config.ARGB_8888, Bitmap.Config.RGB_565,
                Bitmap.Config.ALPHA_8, Bitmap.Config.RGBA_F16};
        Bitmap.Config config = configs[binding.imageDemoConfig.getSelectedItemPosition()];
        Context context = requireContext().getApplicationContext();
        File inputFile = sourceFile;
        submit(() -> executeOperation(context, inputFile, operation, width, height, angle,
                sampleSize, targetSize, corner, config), false);
    }

    @Nullable
    private Integer readNumber(TextInputLayout field, int minimum, int maximum) {
        try {
            int value = Integer.parseInt(field.getEditText().getText().toString().trim());
            if (value >= minimum && value <= maximum) {
                field.setError(null);
                return value;
            }
        } catch (NumberFormatException ignored) {
            // 空输入或无效整数，在输入框显示错误，不进入后台处理。
        }
        field.setError(getString(R.string.image_demo_invalid_number, minimum, maximum));
        return null;
    }

    /** 各方法的实际用法；处理结果直接显示，不以成功提示代替图片结果。 */
    private DemoResult executeOperation(Context context, File inputFile, int operation,
                                        int width, int height, int angle, int sampleSize, int targetSize,
                                        float corner, Bitmap.Config config) throws IOException {
        Bitmap source;
        if (operation == 11) {
            // 按目标文件大小采样读取；true 表示采样后测量编码大小并按需微调尺寸。
            source = ImageUtile.decodeSampledBitmap(inputFile.getAbsolutePath(), targetSize, true);
        } else {
            // 其他操作先读取原图，再执行对应处理。
            source = ImageUtile.decodeBitmap(inputFile.getAbsolutePath());
        }
        if (source == null) {
            return new DemoResult(null, context.getString(R.string.image_demo_failed,
                    context.getString(R.string.image_demo_null)));
        }
        Bitmap result = null;
        String call;
        String detail = "";
        Resources resources = context.getResources();
        try {
            // 文件解码后的默认密度不参与本例尺寸计算，避免 Drawable 按屏幕密度放大像素。
            source.setDensity(Bitmap.DENSITY_NONE);
            if ((operation == 3 || operation == 4)
                    && source.getHeight() * (double) width / source.getWidth() > 2048) {
                // 长图按宽度放大可能产生极高位图，本演示将输出高度限制为 2048px。
                return new DemoResult(null, context.getString(R.string.image_demo_scaled_too_tall));
            }
            switch (operation) {
                // 对应 image_demo_operations 的选项下标，从 0 开始。
                case 1: // 指定采样读取
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inSampleSize = sampleSize;
                    result = ImageUtile.decodeBitmap(inputFile.getAbsolutePath(), options);
                    call = "decodeBitmap(path, options), inSampleSize = " + sampleSize;
                    break;
                case 2: // 指定宽高缩放
                    result = ImageUtile.scaleBitmap(source, width, height);
                    call = "scaleBitmap(bitmap, " + width + ", " + height + ")";
                    break;
                case 3: // 按宽度等比缩放
                    result = ImageUtile.scaleBitmapToWidth(source, width);
                    call = "scaleBitmapToWidth(bitmap, " + width + ")";
                    break;
                case 4: // Drawable 等比缩放
                    Drawable scaled = ImageUtile.scaleDrawableToWidth(resources,
                            new BitmapDrawable(resources, source), width);
                    result = scaled instanceof BitmapDrawable ? ((BitmapDrawable) scaled).getBitmap() : null;
                    call = "scaleDrawableToWidth(resources, drawable, " + width + ")";
                    break;
                case 5: // 创建倒影
                    Drawable reflected = ImageUtile.createReflectedDrawable(resources,
                            new BitmapDrawable(resources, source));
                    result = reflected instanceof BitmapDrawable ? ((BitmapDrawable) reflected).getBitmap() : null;
                    call = "createReflectedDrawable(resources, drawable)";
                    break;
                case 6: // Drawable 转 Bitmap
                    result = ImageUtile.drawableToBitmap(new BitmapDrawable(resources, source));
                    call = "drawableToBitmap(drawable)";
                    break;
                case 7: // 旋转图片
                    result = ImageUtile.rotateBitmap(source, angle);
                    call = "rotateBitmap(bitmap, " + angle + ")";
                    break;
                case 8: // 编码 PNG 并保存
                    byte[] pngBytes = ImageUtile.bitmapToPngBytes(source);
                    call = "bitmapToPngBytes(bitmap)";
                    if (pngBytes != null) {
                        File outputFile = new File(inputFile.getParentFile(), "result.png");
                        try (FileOutputStream output = new FileOutputStream(outputFile)) {
                            output.write(pngBytes);
                        }
                        result = ImageUtile.decodeBitmap(outputFile.getAbsolutePath());
                        detail = context.getString(R.string.image_demo_png_saved, call,
                                pngBytes.length, outputFile.getAbsolutePath());
                    }
                    break;
                case 9: // 计算采样值
                    BitmapFactory.Options bounds = new BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    ImageUtile.decodeBitmap(inputFile.getAbsolutePath(), bounds);
                    int calculatedSample = ImageUtile.calculateInSampleSize(bounds, width, height);
                    detail = context.getString(R.string.image_demo_sample_result, width, height,
                            calculatedSample, bounds.outWidth, bounds.outHeight);
                    bounds.inJustDecodeBounds = false;
                    bounds.inSampleSize = calculatedSample;
                    result = ImageUtile.decodeBitmap(inputFile.getAbsolutePath(), bounds);
                    call = "calculateInSampleSize(options, " + width + ", " + height + ")";
                    break;
                case 10: // 采样读取缩略图
                    result = ImageUtile.decodeSampledBitmap(inputFile.getAbsolutePath());
                    call = "decodeSampledBitmap(path)";
                    break;
                case 11: // 按文件大小采样并微调：decodeSampledBitmap(path, size, true)，size 单位 M
                    result = source;
                    call = "decodeSampledBitmap(path, " + targetSize + ", true)";
                    detail = context.getString(R.string.image_demo_size_sample_result, call,
                            inputFile.getAbsolutePath(), ImageUtile.formatByteSize(inputFile.length()), targetSize);
                    break;
                case 12: // 创建圆角图片
                    result = ImageUtile.createRoundedBitmap(source, corner);
                    call = String.format(Locale.US, "createRoundedBitmap(bitmap, %.0ff)", corner);
                    break;
                case 13: // 复制为 ARGB_8888
                    result = ImageUtile.copyBitmapAsArgb8888(source);
                    call = "copyBitmapAsArgb8888(bitmap)";
                    break;
                case 14: // 指定像素配置复制
                    result = ImageUtile.copyBitmapWithConfig(source, config);
                    call = "copyBitmapWithConfig(bitmap, " + config.name() + ")";
                    break;
                default: // 选项 0：读取图片；其他未知下标也按读取原图处理。
                    result = source;
                    call = "decodeBitmap(\"" + inputFile.getAbsolutePath() + "\")";
                    break;
            }
            if (result == null) {
                return new DemoResult(null, context.getString(R.string.image_demo_failed,
                        call + ": " + context.getString(R.string.image_demo_null)));
            }
            return new DemoResult(result, detail.isEmpty() ? call : detail);
        } finally {
            // 缩放或旋转可能返回原实例，只回收没有交给 ImageView 展示的源位图。
            if (result != source) {
                source.recycle();
            }
        }
    }

    /** 每个视图持有独立线程；过期结果不再更新已销毁或重建的界面。 */
    private void submit(Callable<DemoResult> task, boolean replaceSource) {
        int version = ++requestVersion;
        Context context = requireContext().getApplicationContext();
        binding.imageDemoStatus.setText(replaceSource ? R.string.image_demo_loading : R.string.image_demo_processing);
        setBusy(true);
        worker.execute(() -> {
            DemoResult completed;
            try {
                completed = task.call();
            } catch (Exception | OutOfMemoryError exception) {
                completed = new DemoResult(null, context.getString(R.string.image_demo_failed,
                        exception.getClass().getSimpleName()));
            }
            DemoResult result = completed;
            // PNG/JPG 需要实际编码，必须在后台统计，主线程只更新已计算好的文本。
            String bitmapInfo = result.bitmap == null ? "" : describeBitmap(context, result.bitmap);
            mainHandler.post(() -> {
                if (binding == null || requestVersion != version) {
                    if (result.bitmap != null) {
                        result.bitmap.recycle();
                    }
                    return;
                }
                if (replaceSource && result.bitmap != null) {
                    sourceReady = true;
                    binding.imageDemoSource.setImageBitmap(result.bitmap);
                    binding.imageDemoSourceInfo.setText(bitmapInfo);
                    binding.imageDemoOutput.setImageDrawable(null);
                    binding.imageDemoOutputInfo.setText("");
                } else if (!replaceSource) {
                    binding.imageDemoOutput.setImageBitmap(result.bitmap);
                    binding.imageDemoOutputInfo.setText(bitmapInfo);
                }
                binding.imageDemoStatus.setText(result.detail);
                setBusy(false);
            });
        });
    }

    /** 对同一张位图分别显示像素内存、PNG 编码大小及质量 90 的 JPG 编码大小。 */
    private String describeBitmap(Context context, Bitmap bitmap) {
        long pngBytes = ImageUtile.getPngEncodedSize(bitmap);
        long jpegBytes = ImageUtile.getJpegEncodedSize(bitmap, 90);
        return context.getString(R.string.image_demo_encoded_metadata, bitmap.getWidth(), bitmap.getHeight(),
                ImageUtile.formatBitmapMemorySize(bitmap), ImageUtile.getBitmapConfigName(bitmap),
                ImageUtile.formatByteSize(pngBytes), ImageUtile.formatByteSize(jpegBytes));
    }

    private void setBusy(boolean busy) {
        binding.imageDemoRun.setEnabled(!busy && sourceReady);
        binding.imageDemoPick.setEnabled(!busy);
        binding.imageDemoReset.setEnabled(!busy);
        binding.imageDemoOperation.setEnabled(!busy);
        binding.imageDemoProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        requestVersion++;
        worker.shutdownNow();
        // ImageView 展示过的位图交给系统回收，避免绘制线程仍引用它时手动 recycle。
        binding.imageDemoSource.setImageDrawable(null);
        binding.imageDemoOutput.setImageDrawable(null);
        binding = null;
        sourceReady = false;
        super.onDestroyView();
    }

    private static class DemoResult {
        private final Bitmap bitmap;
        private final String detail;

        private DemoResult(Bitmap bitmap, String detail) {
            this.bitmap = bitmap;
            this.detail = detail;
        }
    }
}
