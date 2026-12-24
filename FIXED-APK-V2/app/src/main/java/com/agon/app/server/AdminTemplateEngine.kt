package com.agon.app.server

import com.agon.app.model.AdminCredentials
import com.agon.app.model.ClientSession
import com.agon.app.model.PortalConfig
import com.agon.app.model.Voucher
import com.agon.app.model.VoucherProfile
import com.agon.app.model.VoucherStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Renders the full browser-based Admin Panel: every management page that exists natively
 * in the Android app (Dashboard, Vouchers, Profiles, Clients, Settings) is mirrored here as
 * a server-rendered HTML page, protected behind the login screen in [MikrotikHttpServer].
 * All actions post back to [MikrotikHttpServer]'s admin routes which write through the
 * exact same [com.agon.app.db.VoucherRepository] / [com.agon.app.data.ConfigRepository]
 * instances used by the native app UI, so both stay perfectly in sync automatically.
 */
object AdminTemplateEngine {

    private val dateFormat = SimpleDateFormat("MMM dd, HH:mm:ss", Locale.getDefault())

    private fun sharedStyles(): String = """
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
        body { background-color: var(--bg-dark); color: var(--text-main); min-height: 100vh; }
        a { color: var(--primary); text-decoration: none; }
        .topbar {
            background: linear-gradient(135deg, #1e293b 0%, #0f172a 100%);
            border-bottom: 1px solid var(--border);
            padding: 14px 20px;
            display: flex;
            align-items: center;
            justify-content: space-between;
            flex-wrap: wrap;
            gap: 10px;
        }
        .brand { display: flex; align-items: center; gap: 10px; }
        .brand .logo { width: 34px; height: 34px; border-radius: 8px; background: var(--primary); display: flex; align-items: center; justify-content: center; font-weight: 900; color: #fff; }
        .brand .title { font-weight: 800; font-size: 16px; }
        .brand .sub { font-size: 11px; color: var(--text-muted); }
        .navtabs { display: flex; gap: 6px; flex-wrap: wrap; }
        .navtabs a {
            padding: 8px 14px;
            border-radius: 8px;
            font-size: 13px;
            font-weight: 700;
            color: var(--text-muted);
            background: transparent;
        }
        .navtabs a.active { background: var(--primary); color: #fff; }
        .navtabs a:hover { background: #243247; color: #fff; }
        .logout-btn { padding: 8px 14px; border-radius: 8px; font-size: 13px; font-weight: 700; background: rgba(239,68,68,0.15); color: #f87171; border: 1px solid var(--danger); }
        .wrap { max-width: 1180px; margin: 0 auto; padding: 20px; }
        .grid { display: grid; gap: 14px; }
        .grid-4 { grid-template-columns: repeat(4, 1fr); }
        .grid-2 { grid-template-columns: repeat(2, 1fr); }
        @media (max-width: 900px) { .grid-4 { grid-template-columns: repeat(2, 1fr); } .grid-2 { grid-template-columns: 1fr; } }
        @media (max-width: 560px) { .grid-4 { grid-template-columns: 1fr; } }
        .card { background: var(--card-bg); border: 1px solid var(--border); border-radius: 12px; padding: 16px; }
        .stat-label { font-size: 11px; color: var(--text-muted); font-weight: 700; text-transform: uppercase; letter-spacing: 0.4px; }
        .stat-val { font-size: 26px; font-weight: 800; margin-top: 6px; }
        .section-title { font-size: 13px; font-weight: 800; color: var(--primary); text-transform: uppercase; letter-spacing: 0.5px; margin-bottom: 12px; }
        table { width: 100%; border-collapse: collapse; font-size: 13px; }
        th { text-align: left; padding: 10px 8px; color: var(--text-muted); font-size: 11px; text-transform: uppercase; border-bottom: 1px solid var(--border); }
        td { padding: 10px 8px; border-bottom: 1px solid #1e293b; vertical-align: middle; }
        tr:hover td { background: rgba(255,255,255,0.02); }
        .pill { display: inline-block; padding: 3px 9px; border-radius: 20px; font-size: 11px; font-weight: 800; }
        .pill-unused { background: rgba(0,163,224,0.15); color: #38bdf8; border: 1px solid rgba(0,163,224,0.4); }
        .pill-active { background: rgba(16,185,129,0.15); color: #34d399; border: 1px solid rgba(16,185,129,0.4); }
        .pill-expired { background: rgba(148,163,184,0.15); color: #94a3b8; border: 1px solid rgba(148,163,184,0.4); }
        .pill-revoked { background: rgba(239,68,68,0.15); color: #f87171; border: 1px solid rgba(239,68,68,0.4); }
        .pill-paused { background: rgba(245,158,11,0.15); color: #fbbf24; border: 1px solid rgba(245,158,11,0.4); }
        .btn { display: inline-block; padding: 7px 12px; border-radius: 7px; font-size: 12px; font-weight: 700; border: none; cursor: pointer; }
        .btn-primary { background: var(--primary); color: #fff; }
        .btn-danger { background: rgba(239,68,68,0.15); color: #f87171; border: 1px solid var(--danger); }
        .btn-outline { background: transparent; color: var(--text-main); border: 1px solid var(--border); }
        .btn-success { background: rgba(16,185,129,0.15); color: #34d399; border: 1px solid var(--success); }
        .btn-sm { padding: 5px 9px; font-size: 11px; }
        .row-actions { display: flex; gap: 6px; flex-wrap: wrap; }
        form.inline { display: inline; }
        label { display: block; font-size: 12px; font-weight: 700; color: var(--text-muted); margin-bottom: 6px; text-transform: uppercase; letter-spacing: 0.3px; }
        input[type=text], input[type=number], input[type=password], select, textarea {
            width: 100%; background: #0f172a; border: 1px solid var(--border); border-radius: 8px;
            padding: 10px 12px; color: #fff; font-size: 14px; margin-bottom: 14px;
        }
        input:focus, select:focus, textarea:focus { outline: none; border-color: var(--primary); }
        .field-row { display: grid; grid-template-columns: repeat(2, 1fr); gap: 14px; }
        @media (max-width: 560px) { .field-row { grid-template-columns: 1fr; } }
        .switch-row { display: flex; align-items: center; justify-content: space-between; padding: 10px 0; border-bottom: 1px solid #1e293b; }
        .switch-row:last-child { border-bottom: none; }
        .badge-count { background: var(--primary); color: #fff; border-radius: 20px; padding: 1px 7px; font-size: 10px; margin-left: 5px; }
        .empty-state { text-align: center; padding: 50px 20px; color: var(--text-muted); }
        .toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px; flex-wrap: wrap; gap: 10px; }
        .mono { font-family: 'Courier New', monospace; }
        .alert { padding: 12px 16px; border-radius: 8px; font-size: 13px; margin-bottom: 16px; }
        .alert-success { background: rgba(16,185,129,0.15); border: 1px solid var(--success); color: #6ee7b7; }
        .alert-danger { background: rgba(239,68,68,0.15); border: 1px solid var(--danger); color: #fca5a5; }
    """.trimIndent()

    /** Escapes untrusted text before embedding it into HTML attributes or markup. */
    internal fun esc(value: Any?): String = (value ?: "").toString()
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    fun renderLoginPage(companyName: String = "MikroTik RouterOS", errorMessage: String? = null): String {
        val safeCompany = esc(companyName)
        val safeError = if (!errorMessage.isNullOrBlank()) {
            """<div class="alert alert-danger">${esc(errorMessage)}</div>"""
        } else ""
        return """
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Admin Login - $safeCompany</title>
    <style>
        ${sharedStyles()}
        body { display: flex; align-items: center; justify-content: center; padding: 16px; }
        .login-box { width: 100%; max-width: 400px; background: var(--surface); border: 1px solid var(--border); border-radius: 16px; overflow: hidden; box-shadow: 0 20px 25px -5px rgba(0,0,0,0.5); }
        .login-header { padding: 28px 24px 20px; text-align: center; border-bottom: 1px solid var(--border); }
        .login-header .logo { width: 48px; height: 48px; border-radius: 12px; background: var(--primary); display: flex; align-items: center; justify-content: center; font-weight: 900; font-size: 22px; color: #fff; margin: 0 auto 12px; }
        .login-header h1 { font-size: 18px; font-weight: 800; }
        .login-header p { font-size: 12px; color: var(--text-muted); margin-top: 4px; }
        .login-body { padding: 24px; }
        .btn-full { width: 100%; padding: 13px; font-size: 14px; }
    </style>
</head>
<body>
    <div class="login-box">
        <div class="login-header">
            <div class="logo">M</div>
            <h1>Admin Control Panel</h1>
            <p>Sign in to manage vouchers, profiles, clients &amp; settings</p>
        </div>
        <div class="login-body">
            $safeError
            <form method="POST" action="/admin/login">
                <label>Username</label>
                <input type="text" name="username" required autofocus autocomplete="username">
                <label>Password</label>
                <input type="password" name="password" required autocomplete="current-password">
                <button type="submit" class="btn btn-primary btn-full">Sign In</button>
            </form>
        </div>
    </div>
</body>
</html>
        """.trimIndent()
    }

    private fun shell(activePage: String, config: PortalConfig, contentHtml: String): String {
        val tabs = listOf(
            "dashboard" to "Dashboard",
            "vouchers" to "Vouchers",
            "profiles" to "Profiles",
            "clients" to "Clients",
            "settings" to "Settings"
        )
        val navHtml = tabs.joinToString("\n") { (key, label) ->
            val cls = if (key == activePage) "active" else ""
            """<a class="$cls" href="/admin/$key">$label</a>"""
        }
        return """
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Admin Panel - ${esc(config.companyName)}</title>
    <style>${sharedStyles()}</style>
</head>
<body>
    <div class="topbar">
        <div class="brand">
            <div class="logo">M</div>
            <div>
                <div class="title">${esc(config.companyName)} — Admin Panel</div>
                <div class="sub">${esc(config.portalTitle)}</div>
            </div>
        </div>
        <div class="navtabs">
            $navHtml
        </div>
        <form method="POST" action="/admin/logout" class="inline">
            <button type="submit" class="logout-btn">Logout</button>
        </form>
    </div>
    <div class="wrap">
        $contentHtml
    </div>
</body>
</html>
        """.trimIndent()
    }

    private fun statusPillClass(status: VoucherStatus): String = when (status) {
        VoucherStatus.UNUSED -> "pill-unused"
        VoucherStatus.ACTIVE -> "pill-active"
        VoucherStatus.EXPIRED -> "pill-expired"
        VoucherStatus.REVOKED -> "pill-revoked"
        VoucherStatus.PAUSED -> "pill-paused"
    }

    fun renderDashboard(
        config: PortalConfig,
        vouchers: List<Voucher>,
        profiles: List<VoucherProfile>,
        sessions: List<ClientSession>,
        isPortalRunning: Boolean
    ): String {
        val activeVouchers = vouchers.count { it.status == VoucherStatus.ACTIVE }
        val expiredVouchers = vouchers.count { it.status == VoucherStatus.EXPIRED }
        val unusedVouchers = vouchers.count { it.status == VoucherStatus.UNUSED }
        val totalBytes = vouchers.sumOf { it.totalUsedBytes }
        val totalMb = totalBytes / (1024 * 1024)
        val authClients = sessions.count { it.isAuthenticated }

        val recentRows = vouchers.take(8).joinToString("\n") { v ->
            """
            <tr>
                <td class="mono">${v.code}</td>
                <td>${v.profileName}</td>
                <td><span class="pill ${statusPillClass(v.status)}">${v.status.name}</span></td>
                <td>${v.boundIp ?: "-"}</td>
            </tr>
            """.trimIndent()
        }

        val content = """
            <div class="grid grid-4">
                <div class="card">
                    <div class="stat-label">Portal Status</div>
                    <div class="stat-val" style="color:${if (isPortalRunning) "#34d399" else "#f87171"}">${if (isPortalRunning) "ONLINE" else "STOPPED"}</div>
                </div>
                <div class="card">
                    <div class="stat-label">Active Clients</div>
                    <div class="stat-val">$authClients</div>
                </div>
                <div class="card">
                    <div class="stat-label">Total Vouchers</div>
                    <div class="stat-val">${vouchers.size}</div>
                </div>
                <div class="card">
                    <div class="stat-label">Data Served</div>
                    <div class="stat-val">$totalMb MB</div>
                </div>
            </div>

            <div style="height:16px"></div>

            <div class="grid grid-4">
                <div class="card">
                    <div class="stat-label">Unused Vouchers</div>
                    <div class="stat-val" style="color:#38bdf8">$unusedVouchers</div>
                </div>
                <div class="card">
                    <div class="stat-label">Active Vouchers</div>
                    <div class="stat-val" style="color:#34d399">$activeVouchers</div>
                </div>
                <div class="card">
                    <div class="stat-label">Expired Vouchers</div>
                    <div class="stat-val" style="color:#94a3b8">$expiredVouchers</div>
                </div>
                <div class="card">
                    <div class="stat-label">Profiles Configured</div>
                    <div class="stat-val">${profiles.size}</div>
                </div>
            </div>

            <div style="height:20px"></div>

            <div class="card">
                <div class="section-title">Recent Vouchers</div>
                <table>
                    <tr><th>Code</th><th>Profile</th><th>Status</th><th>Bound IP</th></tr>
                    $recentRows
                </table>
            </div>
        """.trimIndent()

        return shell("dashboard", config, content)
    }

    fun renderVouchers(
        config: PortalConfig,
        vouchers: List<Voucher>,
        profiles: List<VoucherProfile>,
        message: String? = null
    ): String {
        val messageHtml = if (!message.isNullOrBlank()) """<div class="alert alert-success">${esc(message)}</div>""" else ""

        val profileOptions = profiles.joinToString("\n") { p ->
            """<option value="${p.id}" data-time="${p.timeLimitMinutes}" data-data="${p.dataLimitMb}" data-down="${p.downloadSpeedKbps}" data-up="${p.uploadSpeedKbps}">${p.name}</option>"""
        }

        val rows = vouchers.joinToString("\n") { v ->
            val usedMb = v.totalUsedBytes / (1024 * 1024)
            """
            <tr>
                <td class="mono"><b>${v.code}</b></td>
                <td>${v.profileName}</td>
                <td><span class="pill ${statusPillClass(v.status)}">${v.status.name}</span></td>
                <td>${if (v.timeLimitMinutes > 0) "${v.timeLimitMinutes}m" else "∞"}</td>
                <td>${if (v.dataLimitMb > 0) "${v.dataLimitMb}MB" else "∞"} (used $usedMb)</td>
                <td>${v.boundIp ?: "-"}</td>
                <td>
                    <div class="row-actions">
                        <a class="btn btn-outline btn-sm" href="/admin/vouchers/edit?code=${v.code}">Edit</a>
                        <form class="inline" method="POST" action="/admin/vouchers/extend">
                            <input type="hidden" name="code" value="${v.code}">
                            <input type="hidden" name="minutes" value="60">
                            <button class="btn btn-success btn-sm" type="submit">+1h</button>
                        </form>
                        <form class="inline" method="POST" action="/admin/vouchers/extend">
                            <input type="hidden" name="code" value="${v.code}">
                            <input type="hidden" name="mb" value="1024">
                            <button class="btn btn-success btn-sm" type="submit">+1GB</button>
                        </form>
                        <form class="inline" method="POST" action="/admin/vouchers/revoke" onsubmit="return confirm('Revoke and disconnect this voucher now?')">
                            <input type="hidden" name="code" value="${v.code}">
                            <button class="btn btn-danger btn-sm" type="submit">Revoke</button>
                        </form>
                        <form class="inline" method="POST" action="/admin/vouchers/delete" onsubmit="return confirm('Delete this voucher permanently?')">
                            <input type="hidden" name="id" value="${v.id}">
                            <button class="btn btn-danger btn-sm" type="submit">Delete</button>
                        </form>
                    </div>
                </td>
            </tr>
            """.trimIndent()
        }

        val tableOrEmpty = if (vouchers.isEmpty()) {
            """<div class="empty-state">No vouchers yet. Create one using the forms above.</div>"""
        } else {
            """
            <div style="overflow-x:auto">
            <table>
                <tr><th>Code</th><th>Profile</th><th>Status</th><th>Time</th><th>Data</th><th>Bound IP</th><th>Actions</th></tr>
                $rows
            </table>
            </div>
            """.trimIndent()
        }

        val content = """
            $messageHtml
            <div class="grid grid-2">
                <div class="card">
                    <div class="section-title">Create Custom Voucher</div>
                    <form method="POST" action="/admin/vouchers/create">
                        <label>Voucher Code</label>
                        <input type="text" name="code" placeholder="e.g. MT-CUSTOM-01" required>
                        <label>Profile</label>
                        <select name="profileId" id="createProfileSelect" onchange="fillCreateFromProfile()">
                            $profileOptions
                        </select>
                        <div class="field-row">
                            <div>
                                <label>Time Limit (Mins, 0=Unlimited)</label>
                                <input type="number" name="timeLimitMinutes" id="createTime" value="60">
                            </div>
                            <div>
                                <label>Data Limit (MB, 0=Unlimited)</label>
                                <input type="number" name="dataLimitMb" id="createData" value="1024">
                            </div>
                        </div>
                        <div class="field-row">
                            <div>
                                <label>Download Speed (Kbps)</label>
                                <input type="number" name="downloadSpeedKbps" id="createDown" value="2048">
                            </div>
                            <div>
                                <label>Upload Speed (Kbps)</label>
                                <input type="number" name="uploadSpeedKbps" id="createUp" value="1024">
                            </div>
                        </div>
                        <label>Notes</label>
                        <textarea name="customerNotes" rows="2" placeholder="Optional notes"></textarea>
                        <button type="submit" class="btn btn-primary">Create Voucher</button>
                    </form>
                </div>

                <div class="card">
                    <div class="section-title">Batch Generate Vouchers</div>
                    <form method="POST" action="/admin/vouchers/batch">
                        <label>Profile</label>
                        <select name="profileId">
                            $profileOptions
                        </select>
                        <div class="field-row">
                            <div>
                                <label>How Many</label>
                                <input type="number" name="count" value="10" min="1" max="500">
                            </div>
                            <div>
                                <label>Code Prefix</label>
                                <input type="text" name="prefix" value="MT-">
                            </div>
                        </div>
                        <label>Notes</label>
                        <input type="text" name="notes" placeholder="Optional batch notes">
                        <button type="submit" class="btn btn-primary">Generate Batch</button>
                    </form>
                </div>
            </div>

            <div style="height:20px"></div>

            <div class="card">
                <div class="toolbar">
                    <div class="section-title" style="margin-bottom:0">All Vouchers (${vouchers.size})</div>
                    <form method="POST" action="/admin/vouchers/deleteall" onsubmit="return confirm('Delete ALL vouchers permanently?')">
                        <button type="submit" class="btn btn-danger btn-sm">Delete All</button>
                    </form>
                </div>
                $tableOrEmpty
            </div>

            <script>
                function fillCreateFromProfile() {
                    var sel = document.getElementById('createProfileSelect');
                    var opt = sel.options[sel.selectedIndex];
                    document.getElementById('createTime').value = opt.getAttribute('data-time');
                    document.getElementById('createData').value = opt.getAttribute('data-data');
                    document.getElementById('createDown').value = opt.getAttribute('data-down');
                    document.getElementById('createUp').value = opt.getAttribute('data-up');
                }
            </script>
        """.trimIndent()

        return shell("vouchers", config, content)
    }

    fun renderVoucherEdit(config: PortalConfig, voucher: Voucher, profiles: List<VoucherProfile>): String {
        val profileOptions = profiles.joinToString("\n") { p ->
            val selected = if (p.name == voucher.profileName) "selected" else ""
            """<option value="${p.name}" $selected>${p.name}</option>"""
        }
        val statusOptions = VoucherStatus.values().joinToString("\n") { s ->
            val selected = if (s == voucher.status) "selected" else ""
            """<option value="${s.name}" $selected>${s.name}</option>"""
        }
        val usedMb = voucher.totalUsedBytes / (1024 * 1024)

        val content = """
            <div class="toolbar">
                <div class="section-title" style="margin-bottom:0">Edit Voucher — <span class="mono">${voucher.code}</span></div>
                <a class="btn btn-outline btn-sm" href="/admin/vouchers">&larr; Back to Vouchers</a>
            </div>

            <div class="grid grid-2">
                <div class="card">
                    <div class="section-title">Full Settings Edit</div>
                    <form method="POST" action="/admin/vouchers/edit">
                        <input type="hidden" name="code" value="${voucher.code}">
                        <label>Profile</label>
                        <select name="profileName">
                            $profileOptions
                        </select>
                        <div class="field-row">
                            <div>
                                <label>Time Limit (Mins, 0=Unlimited)</label>
                                <input type="number" name="timeLimitMinutes" value="${voucher.timeLimitMinutes}">
                            </div>
                            <div>
                                <label>Data Limit (MB, 0=Unlimited)</label>
                                <input type="number" name="dataLimitMb" value="${voucher.dataLimitMb}">
                            </div>
                        </div>
                        <div class="field-row">
                            <div>
                                <label>Download Speed (Kbps)</label>
                                <input type="number" name="downloadSpeedKbps" value="${voucher.downloadSpeedKbps}">
                            </div>
                            <div>
                                <label>Upload Speed (Kbps)</label>
                                <input type="number" name="uploadSpeedKbps" value="${voucher.uploadSpeedKbps}">
                            </div>
                        </div>
                        <div class="field-row">
                            <div>
                                <label>Simultaneous Devices</label>
                                <input type="number" name="simultaneousDevices" value="${voucher.simultaneousDevices}">
                            </div>
                            <div>
                                <label>Status</label>
                                <select name="status">
                                    $statusOptions
                                </select>
                            </div>
                        </div>
                        <label>Customer Notes</label>
                        <textarea name="customerNotes" rows="3">${voucher.customerNotes}</textarea>
                        <button type="submit" class="btn btn-primary">Save Changes</button>
                    </form>
                </div>

                <div class="card">
                    <div class="section-title">Voucher Info</div>
                    <table>
                        <tr><td>Status</td><td><span class="pill ${statusPillClass(voucher.status)}">${voucher.status.name}</span></td></tr>
                        <tr><td>Bound IP</td><td>${voucher.boundIp ?: "-"}</td></tr>
                        <tr><td>Bound MAC</td><td>${voucher.boundMac ?: "-"}</td></tr>
                        <tr><td>Used Data</td><td>$usedMb MB</td></tr>
                        <tr><td>Used Time</td><td>${voucher.usedTimeSeconds / 60} mins</td></tr>
                        <tr><td>Created</td><td>${dateFormat.format(Date(voucher.createdTimestamp))}</td></tr>
                    </table>

                    <div style="height:14px"></div>
                    <div class="section-title">Quick Extend (Active/Used Voucher)</div>
                    <form method="POST" action="/admin/vouchers/extend">
                        <input type="hidden" name="code" value="${voucher.code}">
                        <label>Add Extra Minutes</label>
                        <input type="number" name="minutes" value="60">
                        <button type="submit" class="btn btn-success">Add Time</button>
                    </form>
                    <div style="height:8px"></div>
                    <form method="POST" action="/admin/vouchers/extend">
                        <input type="hidden" name="code" value="${voucher.code}">
                        <label>Add Extra Data (MB)</label>
                        <input type="number" name="mb" value="1024">
                        <button type="submit" class="btn btn-success">Add Data</button>
                    </form>
                    <div style="height:14px"></div>
                    <form method="POST" action="/admin/vouchers/revoke" onsubmit="return confirm('Revoke and disconnect this voucher now?')">
                        <input type="hidden" name="code" value="${voucher.code}">
                        <button type="submit" class="btn btn-danger" style="width:100%">Revoke &amp; Disconnect Now</button>
                    </form>
                </div>
            </div>
        """.trimIndent()

        return shell("vouchers", config, content)
    }

    fun renderProfiles(config: PortalConfig, profiles: List<VoucherProfile>, editing: VoucherProfile? = null): String {
        val rows = profiles.joinToString("\n") { p ->
            """
            <tr>
                <td><b>${p.name}</b></td>
                <td>${p.priceDisplay}</td>
                <td>${if (p.timeLimitMinutes > 0) "${p.timeLimitMinutes}m" else "∞"}</td>
                <td>${if (p.dataLimitMb > 0) "${p.dataLimitMb}MB" else "∞"}</td>
                <td>${p.downloadSpeedKbps / 1024}M / ${p.uploadSpeedKbps / 1024}M</td>
                <td>
                    <div class="row-actions">
                        <a class="btn btn-outline btn-sm" href="/admin/profiles?edit=${p.id}">Edit</a>
                        <form class="inline" method="POST" action="/admin/profiles/delete" onsubmit="return confirm('Delete this profile?')">
                            <input type="hidden" name="profileId" value="${p.id}">
                            <button class="btn btn-danger btn-sm" type="submit">Delete</button>
                        </form>
                    </div>
                </td>
            </tr>
            """.trimIndent()
        }

        val formTitle = if (editing != null) "Edit Profile: ${editing.name}" else "Create New Profile"
        val idField = if (editing != null) """<input type="hidden" name="id" value="${editing.id}">""" else ""

        val content = """
            <div class="grid grid-2">
                <div class="card">
                    <div class="section-title">$formTitle</div>
                    <form method="POST" action="/admin/profiles/save">
                        $idField
                        <label>Profile Name</label>
                        <input type="text" name="name" value="${editing?.name ?: ""}" required>
                        <div class="field-row">
                            <div>
                                <label>Time Limit (Mins, 0=Unlimited)</label>
                                <input type="number" name="timeLimitMinutes" value="${editing?.timeLimitMinutes ?: 60}">
                            </div>
                            <div>
                                <label>Data Limit (MB, 0=Unlimited)</label>
                                <input type="number" name="dataLimitMb" value="${editing?.dataLimitMb ?: 1024}">
                            </div>
                        </div>
                        <div class="field-row">
                            <div>
                                <label>Download Speed (Kbps)</label>
                                <input type="number" name="downloadSpeedKbps" value="${editing?.downloadSpeedKbps ?: 2048}">
                            </div>
                            <div>
                                <label>Upload Speed (Kbps)</label>
                                <input type="number" name="uploadSpeedKbps" value="${editing?.uploadSpeedKbps ?: 1024}">
                            </div>
                        </div>
                        <label>Price Display</label>
                        <input type="text" name="priceDisplay" value="${editing?.priceDisplay ?: "$1.00"}">
                        <label>Description</label>
                        <textarea name="description" rows="2">${editing?.description ?: ""}</textarea>
                        <button type="submit" class="btn btn-primary">${if (editing != null) "Save Changes" else "Create Profile"}</button>
                        ${if (editing != null) """<a class="btn btn-outline" href="/admin/profiles" style="margin-left:8px">Cancel</a>""" else ""}
                    </form>
                </div>

                <div class="card">
                    <div class="section-title">All Profiles (${profiles.size})</div>
                    <div style="overflow-x:auto">
                    <table>
                        <tr><th>Name</th><th>Price</th><th>Time</th><th>Data</th><th>Speed (D/U)</th><th>Actions</th></tr>
                        $rows
                    </table>
                    </div>
                </div>
            </div>
        """.trimIndent()

        return shell("profiles", config, content)
    }

    fun renderClients(
        config: PortalConfig,
        sessions: List<ClientSession>,
        blockedClients: Set<String> = emptySet()
    ): String {
        val profiles = VoucherProfile.DEFAULT_PROFILES
        val profileOptions = profiles.joinToString("\n") { p ->
            """<option value="${esc(p.id)}">${esc(p.name)} (${p.timeLimitMinutes}m / ${p.dataLimitMb}MB)</option>"""
        }
        val rows = sessions.joinToString("\n") { s ->
            val isBlocked = blockedClients.contains(s.ipAddress)
            val statusPill = when {
                isBlocked -> """<span class="pill pill-revoked">BLOCKED</span>"""
                s.isAuthenticated -> """<span class="pill pill-active">ONLINE</span>"""
                else -> """<span class="pill pill-paused">UNAUTH</span>"""
            }
            val actionButtons = if (isBlocked) {
                """
                <form class="inline" method="POST" action="/admin/clients/unblock">
                    <input type="hidden" name="ip" value="${esc(s.ipAddress)}">
                    <button class="btn btn-outline btn-sm" type="submit">Unblock</button>
                </form>
                """
            } else {
                """
                <form class="inline" method="POST" action="/admin/clients/kick" onsubmit="return confirm('Disconnect this client now?')">
                    <input type="hidden" name="ip" value="${esc(s.ipAddress)}">
                    <button class="btn btn-danger btn-sm" type="submit">Disconnect</button>
                </form>
                <form class="inline" method="POST" action="/admin/clients/block" onsubmit="return confirm('Block this client permanently?')">
                    <input type="hidden" name="ip" value="${esc(s.ipAddress)}">
                    <button class="btn btn-outline btn-sm" type="submit">Block</button>
                </form>
                ${if (!s.isAuthenticated) """
                <form class="inline" method="POST" action="/admin/clients/authorize">
                    <input type="hidden" name="ip" value="${esc(s.ipAddress)}">
                    <input type="hidden" name="mac" value="${esc(s.macAddress)}">
                    <select name="profileId" style="max-width:130px;padding:6px;font-size:11px">$profileOptions</select>
                    <button class="btn btn-primary btn-sm" type="submit">Authorize</button>
                </form>
                """ else ""}
                """
            }
            """
            <tr>
                <td class="mono">${esc(s.ipAddress)}</td>
                <td class="mono">${esc(s.macAddress.ifBlank { "Unknown" })}</td>
                <td>${esc(s.voucherCode ?: "-")}</td>
                <td>$statusPill</td>
                <td>${s.totalBytes / (1024 * 1024)} MB</td>
                <td>$actionButtons</td>
            </tr>
            """.trimIndent()
        }

        val tableOrEmpty = if (sessions.isEmpty()) {
            """<div class="empty-state">No connected clients right now.</div>"""
        } else {
            """
            <div style="overflow-x:auto">
            <table>
                <tr><th>IP Address</th><th>MAC</th><th>Voucher</th><th>Status</th><th>Usage</th><th>Actions</th></tr>
                $rows
            </table>
            </div>
            """.trimIndent()
        }

        val content = """
            <div class="card">
                <div class="section-title">Connected Clients (${sessions.size})</div>
                $tableOrEmpty
            </div>
            <div class="card" style="margin-top:16px">
                <div class="section-title">Manually Authorize / Whitelist a Device</div>
                <form method="POST" action="/admin/clients/authorize">
                    <div class="field-row">
                        <div><label>Client IP</label><input type="text" name="ip" placeholder="192.168.43.25" required></div>
                        <div><label>Client MAC (optional)</label><input type="text" name="mac" placeholder="AA:BB:CC:DD:EE:FF"></div>
                    </div>
                    <label>Profile</label>
                    <select name="profileId">$profileOptions</select>
                    <div style="height:10px"></div>
                    <button type="submit" class="btn btn-primary">Grant Internet Access</button>
                </form>
            </div>
        """.trimIndent()

        return shell("clients", config, content)
    }

    fun renderSettings(config: PortalConfig, credentials: AdminCredentials, message: String? = null): String {
        val messageHtml = if (!message.isNullOrBlank()) """<div class="alert alert-success">${esc(message)}</div>""" else ""

        fun checked(v: Boolean) = if (v) "checked" else ""

        val content = """
            $messageHtml
            <div class="grid grid-2">
                <div class="card">
                    <div class="section-title">Portal Branding &amp; Text</div>
                    <form method="POST" action="/admin/settings/save">
                        <label>Portal Title</label>
                        <input type="text" name="portalTitle" value="${esc(config.portalTitle)}">
                        <label>Company / Organization Name</label>
                        <input type="text" name="companyName" value="${esc(config.companyName)}">
                        <label>Welcome Announcement</label>
                        <textarea name="welcomeMessage" rows="2">${esc(config.welcomeMessage)}</textarea>
                        <label>Support Helpdesk Contact</label>
                        <input type="text" name="supportContact" value="${esc(config.supportContact)}">

                        <div style="height:6px"></div>
                        <div class="section-title">Network &amp; Firewall Parameters</div>
                        <div class="field-row">
                            <div>
                                <label>Server Port</label>
                                <input type="number" name="serverPort" value="${config.serverPort}">
                            </div>
                            <div>
                                <label>Gateway IP</label>
                                <input type="text" name="gatewayIp" value="${esc(config.gatewayIp)}">
                            </div>
                        </div>
                        <label>Hotspot Interface (e.g. wlan0, ap0)</label>
                        <input type="text" name="hotspotInterface" value="${esc(config.hotspotInterface)}">
                        <label>Session Check Interval (Seconds)</label>
                        <input type="number" name="sessionCheckIntervalSeconds" value="${config.sessionCheckIntervalSeconds}">

                        <div style="height:6px"></div>
                        <div class="section-title">Engine Features</div>
                        <div class="switch-row">
                            <span>Enable Linux 'tc' Bandwidth Throttling</span>
                            <input type="checkbox" name="enableTcThrottling" ${checked(config.enableTcThrottling)}>
                        </div>
                        <div class="switch-row">
                            <span>DNSmasq Captive Domain Spoofing</span>
                            <input type="checkbox" name="enableDnsmasqSpoofing" ${checked(config.enableDnsmasqSpoofing)}>
                        </div>
                        <div class="switch-row">
                            <span>Auto-Drop Unauthenticated Traffic</span>
                            <input type="checkbox" name="enableAutoDropUnauth" ${checked(config.enableAutoDropUnauth)}>
                        </div>
                        <div class="switch-row">
                            <span>Simulate Demo Traffic Flows</span>
                            <input type="checkbox" name="simulateTrafficInDemo" ${checked(config.simulateTrafficInDemo)}>
                        </div>

                        <div style="height:16px"></div>
                        <button type="submit" class="btn btn-primary">Save Portal Settings</button>
                    </form>
                </div>

                <div class="card">
                    <div class="section-title">Admin Panel Login Credentials</div>
                    <form method="POST" action="/admin/settings/credentials">
                        <label>Admin Username</label>
                        <input type="text" name="username" value="${esc(credentials.username)}" required>
                        <label>Admin Password</label>
                        <input type="password" name="password" value="${esc(credentials.password)}" required>
                        <button type="submit" class="btn btn-primary">Update Credentials</button>
                    </form>

                    <div style="height:20px"></div>
                    <div class="section-title">Access URLs</div>
                    <table>
                        <tr><td>Client Login Portal</td><td class="mono">http://${config.gatewayIp}:${config.serverPort}/login</td></tr>
                        <tr><td>Admin Panel</td><td class="mono">http://${config.gatewayIp}:${config.serverPort}/admin</td></tr>
                    </table>
                </div>
            </div>
        """.trimIndent()

        return shell("settings", config, content)
    }
}
