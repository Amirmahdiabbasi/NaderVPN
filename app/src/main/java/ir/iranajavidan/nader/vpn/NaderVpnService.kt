package ir.iranajavidan.nader.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class NaderVpnService : VpnService() {

    companion object {

        const val ACTION_CONNECT =
            "ir.iranajavidan.nader.CONNECT"

        const val ACTION_DISCONNECT =
            "ir.iranajavidan.nader.DISCONNECT"

        const val EXTRA_CONFIG =
            "wireguard_config"

        private const val CHANNEL_ID =
            "nader_controller"

        private const val NOTIFICATION_ID = 1001
    }

    private val scope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.IO
        )

    private val running =
        AtomicBoolean(false)

    private var vpnInterface:
        ParcelFileDescriptor? = null

    private var xrayCore:
        XrayCoreManager? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            ACTION_CONNECT -> {

                val config =
                    intent.getStringExtra(EXTRA_CONFIG)

                if (config.isNullOrBlank()) {

                    updateNotification(
                        "کانفیگ خالی است"
                    )

                    stopSelf()

                } else {

                    connect(config)
                }
            }

            ACTION_DISCONNECT -> {

                disconnect()
            }
        }

        return START_NOT_STICKY
    }

    private fun connect(
        configText: String
    ) {

        if (!running.compareAndSet(
                false,
                true
            )
        ) {
            return
        }

        createNotificationChannel()

        startForeground(
            NOTIFICATION_ID,
            notification(
                "در حال اتصال..."
            )
        )

        scope.launch {

            try {

                /*
                 * ساخت رابط TUN
                 */
                val builder =
                    Builder()
                        .setSession(
                            "Nader VPN"
                        )
                        .addAddress(
                            "10.0.0.2",
                            32
                        )
                        .addRoute(
                            "0.0.0.0",
                            0
                        )
                        .addDnsServer(
                            "8.8.8.8"
                        )

                if (
                    Build.VERSION.SDK_INT >=
                    Build.VERSION_CODES.LOLLIPOP
                ) {
                    builder.addRoute(
                        "::",
                        0
                    )
                }

                val tun =
                    builder.establish()

                check(tun != null) {
                    "ایجاد رابط VPN ناموفق بود"
                }

                vpnInterface = tun

                /*
                 * ساخت موتور Xray
                 */
                val core =
                    XrayCoreManager(
                        this@NaderVpnService
                    )

                xrayCore = core

                /*
                 * اجرای واقعی Xray
                 */
                core.start(
                    vpnInterface = tun,
                    configText = configText
                ).getOrThrow()

                updateNotification(
                    "نادر VPN متصل است"
                )

            } catch (e: Exception) {

                running.set(false)

                runCatching {
                    xrayCore?.stop()
                }

                xrayCore = null

                runCatching {
                    vpnInterface?.close()
                }

                vpnInterface = null

                updateNotification(
                    "اتصال ناموفق: ${
                        e.message ?: "خطای نامشخص"
                    }"
                )

                stopForeground(
                    STOP_FOREGROUND_REMOVE
                )

                stopSelf()
            }
        }
    }

    private fun disconnect() {

        if (!running.compareAndSet(
                true,
                false
            )
        ) {
            return
        }

        scope.launch {

            runCatching {
                xrayCore?.stop()
            }

            xrayCore = null

            runCatching {
                vpnInterface?.close()
            }

            vpnInterface = null

            stopForeground(
                STOP_FOREGROUND_REMOVE
            )

            stopSelf()
        }
