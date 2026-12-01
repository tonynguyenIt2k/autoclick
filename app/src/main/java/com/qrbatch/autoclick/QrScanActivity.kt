package com.qrbatch.autoclick

import android.widget.TextView
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.DecoratedBarcodeView

class QrScanActivity : CaptureActivity() {
    private var torchOn = false

    override fun initializeContent(): DecoratedBarcodeView {
        setContentView(R.layout.activity_qr_scan)
        val scanner = findViewById<DecoratedBarcodeView>(R.id.zxing_barcode_scanner)

        findViewById<TextView>(R.id.qr_scan_close_btn)?.setOnClickListener {
            finish()
        }

        val torchBtn = findViewById<TextView>(R.id.qr_scan_torch_btn)
        torchBtn?.setOnClickListener {
            torchOn = !torchOn
            try {
                if (torchOn) {
                    scanner.setTorchOn()
                    torchBtn.text = "Tắt đèn"
                } else {
                    scanner.setTorchOff()
                    torchBtn.text = "Đèn flash"
                }
            } catch (_: Exception) {
                torchOn = false
                torchBtn.text = "Đèn flash"
            }
        }
        return scanner
    }
}
