package com.example.fitlocket.widget

import com.example.fitlocket.R

/**
 * Widget FitLocket kích thước lớn (4x2).
 * Dùng chung logic [FitLocketWidget] nhưng với layout riêng hiển thị thêm calo.
 */
class FitLocketWidgetLarge : FitLocketWidget() {
    override fun getWidgetLayout(): Int = R.layout.fitlocket_widget_large
}
