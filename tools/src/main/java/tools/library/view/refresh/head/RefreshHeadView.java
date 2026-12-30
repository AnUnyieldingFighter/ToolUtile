package tools.library.view.refresh.head;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.RelativeLayout;

import com.lib.tools.R;
import com.bumptech.glide.Glide;

/**
 * 下拉刷新头部视图，切换刷新加载动画和完成时的标志图片。
 */
public class RefreshHeadView extends RelativeLayout {
    public RefreshHeadView(Context context) {
        super(context);
        init(context);
    }

    public RefreshHeadView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public RefreshHeadView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    public RefreshHeadView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        init(context);
    }

    private void init(Context context) {
        View view = LayoutInflater.from(context).inflate(R.layout.tools_refresh_head, this);
        initView(view);
    }

    private ImageView ivLoadData;
    private ImageView ivLoadLogo;

    private void initView(View view) {
        ivLoadData = view.findViewById(R.id.tools_refresh_animation);
        Glide.with(this).asGif().load(R.drawable.tools_refresh_loading).into(ivLoadData);
        ivLoadLogo = view.findViewById(R.id.tools_refresh_logo);
        setCompleted();
    }

    public void setLoading() {
        ivLoadData.setVisibility(View.VISIBLE);
        ivLoadLogo.setVisibility(View.GONE);
    }

    public void setCompleted() {
        ivLoadData.setVisibility(View.GONE);
        ivLoadLogo.setVisibility(View.VISIBLE);
    }
}
