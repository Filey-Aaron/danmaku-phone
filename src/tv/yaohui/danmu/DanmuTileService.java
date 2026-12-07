package tv.yaohui.danmu;

import android.annotation.TargetApi;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

/**
 * 下拉快速设置里的「弹幕」开关。
 * 点一下切换 enabled，长按需打开设置页。
 * 开关状态写进 DanmuConfig（SharedPreferences），无障碍服务每 1.5 秒比对配置指纹自动生效：
 * 关 → hideOverlay()（服务留着，弹幕不显示）；开 → showOverlay() 立刻铺回。
 */
@TargetApi(Build.VERSION_CODES.N)
public class DanmuTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        DanmuConfig c = DanmuConfig.load(this);
        c.enabled = !c.enabled;
        c.save(this);
        updateTile();
        Toast.makeText(this, c.enabled ? "弹幕已开启" : "弹幕已隐藏", Toast.LENGTH_SHORT).show();
        // 主动发一次广播，让服务立即重载（指纹比对是 1.5 秒兜底）
        sendBroadcast(new Intent("tv.yaohui.danmu.RELOAD").setPackage(getPackageName()));
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean on = DanmuConfig.load(this).enabled;
        tile.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(on ? "点关·长按设置" : "点开·长按设置");
        }
        tile.updateTile();
    }
}
