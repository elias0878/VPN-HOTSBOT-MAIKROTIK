package com.agon.app.server

import com.agon.app.model.ClientSession
import com.agon.app.model.PortalConfig
import com.agon.app.model.Voucher
import com.agon.app.model.VoucherProfile

object PortalTemplateEngine {

    /** Escape untrusted values before injecting them into HTML or inline JavaScript. */
    internal fun esc(value: Any?): String = (value ?: "").toString()
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    private fun jsString(value: Any?): String = (value ?: "").toString()
        .replace("\\", "\\\\")
        .replace("'", "\\'")
        .replace("\n", " ")
        .replace("\r", " ")

    fun renderBlockedPage(config: PortalConfig, clientIp: String): String {
        val safeCompany = esc(config.companyName)
        val safeIp = esc(clientIp)
        return """
<!DOCTYPE html>
<html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Access Blocked - $safeCompany</title>
<style>body{background:#0f172a;color:#f8fafc;font-family:sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:20px}
.box{max-width:420px;background:#1e293b;border:1px solid #ef4444;border-radius:16px;padding:28px;text-align:center}
h1{color:#fca5a5;font-size:20px}p{color:#94a3b8;font-size:14px;line-height:1.6}code{color:#38bdf8}</style>
</head><body><div class="box"><h1>Access Blocked</h1>
<p>This device (<code>$safeIp</code>) has been blocked by the network administrator of $safeCompany.
Contact the support desk for assistance.</p></div></body></html>
        """.trimIndent()
    }

    fun renderLoginPage(
        config: PortalConfig,
        clientIp: String,
        profiles: List<VoucherProfile>,
        sampleVouchers: List<Voucher> = emptyList(),
        errorMessage: String? = null,
        successMessage: String? = null
    ): String {
        val errorHtml = if (!errorMessage.isNullOrBlank()) {
            """<div class="alert alert-danger"><i class="icon-warning"></i> ${esc(errorMessage)}</div>"""
        } else ""

        val successHtml = if (!successMessage.isNullOrBlank()) {
            """<div class="alert alert-success"><i class="icon-check"></i> ${esc(successMessage)}</div>"""
        } else ""

        val profileCards = profiles.joinToString("\n") { p ->
            val timeText = if (p.timeLimitMinutes > 0) "${p.timeLimitMinutes} Mins" else "Unlimited"
            val dataText = if (p.dataLimitMb > 0) "${p.dataLimitMb} MB" else "Unlimited"
            val speedText = if (p.downloadSpeedKbps > 0) "${p.downloadSpeedKbps / 1024} Mbps" else "Max Speed"
            """
            <div class="package-card" style="border-top-color: ${esc(p.badgeColorHex)};">
                <div class="package-badge" style="background: ${esc(p.badgeColorHex)};">${esc(p.name)}</div>
                <div class="package-price">${esc(p.priceDisplay)}</div>
                <div class="package-feature">⏱ $timeText</div>
                <div class="package-feature">📊 $dataText Quota</div>
                <div class="package-feature">⚡ Up to $speedText</div>
            </div>
            """.trimIndent()
        }

        val testButtons = sampleVouchers.filter { it.status == com.agon.app.model.VoucherStatus.UNUSED }.take(4).joinToString(" ") { v ->
            """<button type="button" class="btn-sample" onclick="fillCode('${jsString(v.code)}')">${esc(v.code)} (${esc(v.profileName)})</button>"""
        }

        return """
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
    <title>${esc(config.portalTitle)}</title>
    <style>
        :root {
            --bg-dark: #0f172a;
            --surface: #1e293b;
            --card-bg: #243247;
            --border: #334155;
            --primary: #00A3E0;
            --primary-hover: #0284c7;
            --text-main: #f8fafc;
            --text-muted: #94a3b8;
            --success: #10b981;
            --danger: #ef4444;
            --warning: #f59e0b;
        }
        * { box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Oxygen, Ubuntu, sans-serif; }
        body {
            background-color: var(--bg-dark);
            color: var(--text-main);
            min-height: 100vh;
            display: flex;
            flex-direction: column;
            align-items: center;
            justify-content: center;
            padding: 16px;
        }
        .container {
            width: 100%;
            max-width: 480px;
            background: var(--surface);
            border: 1px solid var(--border);
            border-radius: 16px;
            box-shadow: 0 20px 25px -5px rgba(0, 0, 0, 0.5), 0 8px 10px -6px rgba(0, 0, 0, 0.5);
            overflow: hidden;
        }
        .header {
            background: linear-gradient(135deg, #1e293b 0%, #0f172a 100%);
            padding: 24px;
            text-align: center;
            border-bottom: 1px solid var(--border);
            position: relative;
        }
        .header::after {
            content: '';
            position: absolute;
            bottom: 0;
            left: 0;
            right: 0;
            height: 3px;
            background: linear-gradient(90deg, #00A3E0, #38bdf8, #10b981);
        }
        .brand-logo {
            display: inline-flex;
            align-items: center;
            gap: 10px;
            margin-bottom: 8px;
        }
        .logo-icon {
            width: 36px;
            height: 36px;
            background: var(--primary);
            border-radius: 8px;
            display: flex;
            align-items: center;
            justify-content: center;
            font-weight: 900;
            font-size: 20px;
            color: #fff;
            box-shadow: 0 0 15px rgba(0, 163, 224, 0.5);
        }
        .brand-title {
            font-size: 22px;
            font-weight: 700;
            letter-spacing: -0.5px;
            color: var(--text-main);
        }
        .brand-subtitle {
            font-size: 13px;
            color: var(--text-muted);
            margin-top: 4px;
        }
        .system-pill {
            display: inline-block;
            background: rgba(0, 163, 224, 0.15);
            color: #38bdf8;
            font-size: 11px;
            font-weight: 600;
            padding: 4px 10px;
            border-radius: 20px;
            margin-top: 10px;
            border: 1px solid rgba(0, 163, 224, 0.3);
        }
        .content {
            padding: 24px;
        }
        .alert {
            padding: 12px 16px;
            border-radius: 8px;
            font-size: 14px;
            margin-bottom: 20px;
            display: flex;
            align-items: center;
            gap: 10px;
        }
        .alert-danger {
            background: rgba(239, 68, 68, 0.15);
            border: 1px solid var(--danger);
            color: #fca5a5;
        }
        .alert-success {
            background: rgba(16, 185, 129, 0.15);
            border: 1px solid var(--success);
            color: #6ee7b7;
        }
        .form-group {
            margin-bottom: 20px;
        }
        label {
            display: block;
            font-size: 13px;
            font-weight: 600;
            color: var(--text-muted);
            margin-bottom: 8px;
            text-transform: uppercase;
            letter-spacing: 0.5px;
        }
        .input-wrapper {
            position: relative;
        }
        .input-code {
            width: 100%;
            background: #0f172a;
            border: 2px solid var(--border);
            border-radius: 10px;
            padding: 16px 20px;
            font-size: 20px;
            font-weight: 700;
            color: #fff;
            letter-spacing: 2px;
            text-align: center;
            text-transform: uppercase;
            transition: all 0.2s ease;
        }
        .input-code:focus {
            outline: none;
            border-color: var(--primary);
            box-shadow: 0 0 0 4px rgba(0, 163, 224, 0.25);
        }
        .input-code::placeholder {
            color: #475569;
            letter-spacing: normal;
            font-size: 16px;
            font-weight: normal;
        }
        .btn-submit {
            width: 100%;
            background: linear-gradient(135deg, #00A3E0 0%, #0284c7 100%);
            color: #fff;
            border: none;
            border-radius: 10px;
            padding: 16px;
            font-size: 16px;
            font-weight: 700;
            cursor: pointer;
            box-shadow: 0 4px 12px rgba(0, 163, 224, 0.4);
            transition: all 0.2s ease;
            display: flex;
            align-items: center;
            justify-content: center;
            gap: 8px;
        }
        .btn-submit:hover {
            transform: translateY(-1px);
            box-shadow: 0 6px 16px rgba(0, 163, 224, 0.6);
        }
        .btn-submit:active {
            transform: translateY(1px);
        }
        .sample-section {
            margin-top: 20px;
            padding-top: 16px;
            border-top: 1px dashed var(--border);
        }
        .sample-title {
            font-size: 12px;
            color: var(--text-muted);
            margin-bottom: 10px;
            text-align: center;
        }
        .sample-chips {
            display: flex;
            flex-wrap: wrap;
            gap: 8px;
            justify-content: center;
        }
        .btn-sample {
            background: #243247;
            border: 1px solid var(--border);
            color: #38bdf8;
            font-size: 12px;
            font-weight: 600;
            padding: 6px 12px;
            border-radius: 6px;
            cursor: pointer;
            transition: all 0.15s ease;
        }
        .btn-sample:hover {
            background: #334155;
            border-color: #38bdf8;
        }
        .packages-grid {
            margin-top: 24px;
            display: grid;
            grid-template-columns: repeat(2, 1fr);
            gap: 12px;
        }
        .package-card {
            background: var(--card-bg);
            border: 1px solid var(--border);
            border-top: 3px solid var(--primary);
            border-radius: 10px;
            padding: 12px;
            text-align: center;
        }
        .package-badge {
            display: inline-block;
            font-size: 10px;
            font-weight: 700;
            color: #fff;
            padding: 2px 8px;
            border-radius: 4px;
            margin-bottom: 6px;
            text-transform: uppercase;
        }
        .package-price {
            font-size: 18px;
            font-weight: 800;
            color: #fff;
            margin-bottom: 6px;
        }
        .package-feature {
            font-size: 11px;
            color: var(--text-muted);
            margin-top: 2px;
        }
        .client-info-bar {
            margin-top: 20px;
            background: #0f172a;
            border-radius: 8px;
            padding: 10px 14px;
            font-size: 11px;
            color: var(--text-muted);
            display: flex;
            justify-content: space-between;
        }
        .client-info-bar span b {
            color: #e2e8f0;
        }
        .footer {
            padding: 16px;
            text-align: center;
            font-size: 12px;
            color: var(--text-muted);
            border-top: 1px solid var(--border);
            background: #0f172a;
        }
    </style>
</head>
<body>
    <div class="container">
        <div class="header">
            <div class="brand-logo">
                <div class="logo-icon">M</div>
                <div class="brand-title">${esc(config.companyName)}</div>
            </div>
            <div class="brand-subtitle">${esc(config.welcomeMessage)}</div>
            <div class="system-pill">🔒 Mikrotik RouterOS Hotspot v7.14</div>
        </div>

        <div class="content">
            $errorHtml
            $successHtml

            <form action="/login" method="POST">
                <div class="form-group">
                    <label for="voucher_code">Enter Voucher Code / PIN</label>
                    <div class="input-wrapper">
                        <input type="text" id="voucher_code" name="code" class="input-code" placeholder="e.g. MT-1HR-DEMO" required autofocus autocomplete="off" autocorrect="off" autocapitalize="characters">
                    </div>
                </div>
                <button type="submit" class="btn-submit">
                    <span>CONNECT TO INTERNET</span> ➔
                </button>
            </form>

            ${if (testButtons.isNotEmpty()) """
            <div class="sample-section">
                <div class="sample-title">⚡ Quick Test Vouchers (Click to autofill):</div>
                <div class="sample-chips">
                    $testButtons
                </div>
            </div>
            """ else ""}

            <div class="packages-grid">
                $profileCards
            </div>

            <div class="client-info-bar">
                <span>Client IP: <b>${esc(clientIp)}</b></span>
                <span>Gateway: <b>${esc(config.gatewayIp)}</b></span>
            </div>
        </div>

        <div class="footer">
            ${esc(config.supportContact)}<br>
            Powered by MikroTik RouterOS Captive Gateway
        </div>
    </div>

    <script>
        function fillCode(code) {
            var el = document.getElementById('voucher_code');
            el.value = code;
            el.focus();
        }
    </script>
</body>
</html>
        """.trimIndent()
    }

    fun renderStatusPage(
        config: PortalConfig,
        session: ClientSession,
        voucher: Voucher
    ): String {
        val totalSeconds = voucher.timeLimitMinutes * 60L
        val remSeconds = voucher.remainingTimeSeconds ?: (3600L)
        val dataLimitMb = voucher.dataLimitMb
        val usedMb = voucher.totalUsedBytes / (1024 * 1024)
        val remMb = voucher.remainingDataMb ?: 0L

        val speedDown = if (voucher.downloadSpeedKbps > 0) "${voucher.downloadSpeedKbps / 1024} Mbps" else "Uncapped"
        val speedUp = if (voucher.uploadSpeedKbps > 0) "${voucher.uploadSpeedKbps / 1024} Mbps" else "Uncapped"

        return """
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
    <title>Active Session - ${config.portalTitle}</title>
    <style>
        :root {
            --bg-dark: #0f172a;
            --surface: #1e293b;
            --card-bg: #243247;
            --border: #334155;
            --primary: #00A3E0;
            --text-main: #f8fafc;
            --text-muted: #94a3b8;
            --success: #10b981;
            --danger: #ef4444;
            --warning: #f59e0b;
        }
        * { box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
        body {
            background-color: var(--bg-dark);
            color: var(--text-main);
            min-height: 100vh;
            display: flex;
            align-items: center;
            justify-content: center;
            padding: 16px;
        }
        .container {
            width: 100%;
            max-width: 460px;
            background: var(--surface);
            border: 1px solid var(--border);
            border-radius: 16px;
            box-shadow: 0 20px 25px -5px rgba(0, 0, 0, 0.5);
            overflow: hidden;
        }
        .status-header {
            background: linear-gradient(135deg, #065f46 0%, #0f172a 100%);
            padding: 24px;
            text-align: center;
            border-bottom: 1px solid var(--border);
            position: relative;
        }
        .status-badge {
            display: inline-flex;
            align-items: center;
            gap: 6px;
            background: rgba(16, 185, 129, 0.2);
            color: #34d399;
            border: 1px solid #10b981;
            padding: 6px 14px;
            border-radius: 20px;
            font-size: 13px;
            font-weight: 700;
            text-transform: uppercase;
            letter-spacing: 0.5px;
        }
        .pulse-dot {
            width: 8px;
            height: 8px;
            background: #10b981;
            border-radius: 50%;
            box-shadow: 0 0 8px #10b981;
            animation: pulse 1.5s infinite;
        }
        @keyframes pulse { 0% { opacity: 0.4; } 50% { opacity: 1; } 100% { opacity: 0.4; } }
        .session-title {
            font-size: 20px;
            font-weight: 700;
            margin-top: 12px;
            color: #fff;
        }
        .voucher-pill {
            display: inline-block;
            background: #1e293b;
            color: #38bdf8;
            font-size: 14px;
            font-weight: 800;
            padding: 4px 12px;
            border-radius: 6px;
            margin-top: 6px;
            letter-spacing: 1px;
            border: 1px solid var(--border);
        }
        .content {
            padding: 20px;
        }
        .stats-grid {
            display: grid;
            grid-template-columns: repeat(2, 1fr);
            gap: 12px;
            margin-bottom: 20px;
        }
        .stat-card {
            background: var(--card-bg);
            border: 1px solid var(--border);
            border-radius: 12px;
            padding: 14px;
            text-align: center;
        }
        .stat-label {
            font-size: 11px;
            color: var(--text-muted);
            text-transform: uppercase;
            font-weight: 600;
            margin-bottom: 4px;
        }
        .stat-val {
            font-size: 20px;
            font-weight: 800;
            color: #fff;
        }
        .stat-sub {
            font-size: 11px;
            color: var(--primary);
            margin-top: 2px;
        }
        .info-list {
            background: #0f172a;
            border-radius: 10px;
            padding: 12px 16px;
            margin-bottom: 20px;
            border: 1px solid var(--border);
        }
        .info-row {
            display: flex;
            justify-content: space-between;
            padding: 8px 0;
            font-size: 13px;
            border-bottom: 1px solid #1e293b;
        }
        .info-row:last-child {
            border-bottom: none;
        }
        .info-row .label {
            color: var(--text-muted);
        }
        .info-row .val {
            font-weight: 600;
            color: #e2e8f0;
        }
        .actions {
            display: flex;
            gap: 10px;
        }
        .btn {
            flex: 1;
            padding: 14px;
            border-radius: 10px;
            font-size: 14px;
            font-weight: 700;
            border: none;
            cursor: pointer;
            text-align: center;
            text-decoration: none;
            transition: all 0.2s;
        }
        .btn-refresh {
            background: #243247;
            color: #38bdf8;
            border: 1px solid var(--border);
        }
        .btn-logout {
            background: rgba(239, 68, 68, 0.2);
            color: #f87171;
            border: 1px solid var(--danger);
        }
        .btn:hover {
            opacity: 0.9;
            transform: translateY(-1px);
        }
        .footer {
            padding: 14px;
            text-align: center;
            font-size: 12px;
            color: var(--text-muted);
            border-top: 1px solid var(--border);
            background: #0f172a;
        }
    </style>
</head>
<body>
    <div class="container">
        <div class="status-header">
            <div class="status-badge">
                <div class="pulse-dot"></div>
                Internet Connected
            </div>
            <div class="session-title">${voucher.profileName}</div>
            <div class="voucher-pill">${voucher.code}</div>
        </div>

        <div class="content">
            <div class="stats-grid">
                <div class="stat-card">
                    <div class="stat-label">Remaining Time</div>
                    <div class="stat-val" id="countdown-timer">--:--:--</div>
                    <div class="stat-sub">${if (voucher.timeLimitMinutes > 0) "${voucher.timeLimitMinutes} Mins Plan" else "Unlimited"}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Data Quota</div>
                    <div class="stat-val">${if (dataLimitMb > 0) "$remMb MB" else "Unlimited"}</div>
                    <div class="stat-sub">${usedMb} MB Used</div>
                </div>
            </div>

            <div class="info-list">
                <div class="info-row">
                    <span class="label">IP Address</span>
                    <span class="val">${session.ipAddress}</span>
                </div>
                <div class="info-row">
                    <span class="label">MAC Address</span>
                    <span class="val">${session.macAddress.ifBlank { "Auto-Assigned" }}</span>
                </div>
                <div class="info-row">
                    <span class="label">Bandwidth Limit</span>
                    <span class="val">⬇ $speedDown / ⬆ $speedUp</span>
                </div>
                <div class="info-row">
                    <span class="label">Gateway Server</span>
                    <span class="val">${config.gatewayIp}</span>
                </div>
            </div>

            <div class="actions">
                <a href="/status" class="btn btn-refresh">🔄 Refresh</a>
                <a href="/logout" class="btn btn-logout">⏻ Disconnect</a>
            </div>
        </div>

        <div class="footer">
            ${esc(config.supportContact)}<br>
            MikroTik RouterOS Captive Portal
        </div>
    </div>

    <script>
        var secondsLeft = $remSeconds;
        var isUnlimited = ${voucher.timeLimitMinutes <= 0};

        function updateTimer() {
            if (isUnlimited) {
                document.getElementById('countdown-timer').innerText = "Unlimited";
                return;
            }
            if (secondsLeft <= 0) {
                document.getElementById('countdown-timer').innerText = "00:00:00";
                window.location.reload();
                return;
            }
            var h = Math.floor(secondsLeft / 3600);
            var m = Math.floor((secondsLeft % 3600) / 60);
            var s = secondsLeft % 60;

            var str = (h < 10 ? "0" + h : h) + ":" +
                      (m < 10 ? "0" + m : m) + ":" +
                      (s < 10 ? "0" + s : s);
            document.getElementById('countdown-timer').innerText = str;
            secondsLeft--;
        }

        setInterval(updateTimer, 1000);
        updateTimer();
    </script>
</body>
</html>
        """.trimIndent()
    }
}
