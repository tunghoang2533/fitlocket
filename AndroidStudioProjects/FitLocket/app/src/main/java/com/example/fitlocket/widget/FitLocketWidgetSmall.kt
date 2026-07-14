package com.example.fitlocket.widget

import com.example.fitlocket.R

/**
 * Widget FitLocket kích thước nhỏ (2x2).
 * Dùng chung logic [FitLocketWidget] nhưng với layout riêng.
 */
class FitLocketWidgetSmall : FitLocketWidget() {
    override fun getWidgetLayout(): Int = R.layout.fitlocket_widget_small
}
