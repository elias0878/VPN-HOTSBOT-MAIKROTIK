package com.agon.app.model

import kotlinx.serialization.Serializable

enum class ClientStatus {
    ONLINE,          // authenticated & active voucher
    UNAUTHORIZED,    // connected but not logged in
    BLOCKED,         // blocked by admin
    EXPIRED,         // voucher time/data exhausted
    PAUSED,          // voucher paused after disconnect
    OFFLINE          // no longer seen in ARP/DHCP
}

enum class RestrictionType {
    DOMAIN,   // e.g. facebook.com (matched via per-client DNS filter)
    KEYWORD,  // substring in domain (e.g. tiktok)
    IP,       // exact IPv4
    CIDR,     // e.g. 192.168.1.0/24
    PORT      // TCP/UDP destination port
}

@Serializable
data class ClientRestriction(
    val id: String,
    val clientKey: String,          // client IP or MAC
    val type: RestrictionType,
    val target: String,
    val enabled: Boolean = true,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class BlockedClientRecord(
    val ip: String,
    val mac: String = "",
    val name: String = "",
    val reason: String = "",
    val blockedAt: Long = System.currentTimeMillis()
)

@Serializable
data class LoginCustomization(
    val useCustomHtml: Boolean = false,
    val customHtml: String = DEFAULT_ARABIC_LOGIN_HTML,
    val customCss: String = "",
    val customJs: String = "",
    val title: String = "بوابة الإنترنت",
    val companyName: String = "MikroTik HotSpot",
    val welcomeMessage: String = "مرحباً بك في شبكتنا اللاسلكية، أدخل رمز القسيمة للاتصال بالإنترنت",
    val buttonText: String = "اتصال بالإنترنت",
    val codePlaceholder: String = "أدخل رمز القسيمة هنا",
    val footerText: String = "للدعم الفني تواصل مع إدارة الشبكة",
    val logoText: String = "م",
    val announcementText: String = "",
    val primaryColor: String = "#00C2D1",
    val secondaryColor: String = "#0EA5E9",
    val backgroundColor: String = "#071322",
    val surfaceColor: String = "#0F2135",
    val textColor: String = "#F8FAFC",
    val mutedColor: String = "#93A7BE",
    val borderRadius: Int = 18,
    val direction: String = "rtl",
    val showClientInfo: Boolean = true,
    val showFooter: Boolean = true,
    val showLogo: Boolean = true,
    val fontFamily: String = "'Cairo','Tajawal','Segoe UI',Tahoma,sans-serif"
) {
    companion object {
        /** Brand-new Arabic RTL login design: NO cards, NO sample vouchers.
         *  Every value/color/text can be edited from the Admin Panel or native Settings.
         *  Placeholders: {{TITLE}} {{COMPANY}} {{WELCOME}} {{CLIENT_IP}} {{GATEWAY}}
         *  {{ERROR}} {{ACTION_URL}} {{BUTTON_TEXT}} {{PLACEHOLDER}} {{FOOTER}}
         *  {{LOGO}} {{ANNOUNCEMENT}} {{PRIMARY}} {{SECONDARY}} {{BG}} {{SURFACE}}
         *  {{TEXT}} {{MUTED}} {{RADIUS}} {{DIR}} {{FONT}} {{CUSTOM_CSS}} {{CUSTOM_JS}}
         */
        const val DEFAULT_ARABIC_LOGIN_HTML = """<!DOCTYPE html>
<html lang="ar" dir="{{DIR}}">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<title>{{TITLE}}</title>
<style>
:root{--primary:{{PRIMARY}};--secondary:{{SECONDARY}};--bg:{{BG}};--surface:{{SURFACE}};--text:{{TEXT}};--muted:{{MUTED}};--radius:{{RADIUS}}px;--font:{{FONT}}}
*{box-sizing:border-box;margin:0;padding:0}
html,body{min-height:100%}
body{font-family:var(--font);background:radial-gradient(circle at 50% -10%,rgba(0,194,209,.16),transparent 55%),var(--bg);color:var(--text);display:flex;align-items:center;justify-content:center;padding:20px;direction:{{DIR}};-webkit-font-smoothing:antialiased}
.glow{position:fixed;width:420px;height:420px;border-radius:50%;background:var(--primary);opacity:.07;filter:blur(90px);top:-140px;pointer-events:none}
.wrap{width:100%;max-width:430px;position:relative;z-index:1}
.brand{display:flex;flex-direction:column;align-items:center;text-align:center;margin-bottom:26px}
.logo{width:66px;height:66px;border-radius:20px;background:linear-gradient(145deg,var(--primary),var(--secondary));display:flex;align-items:center;justify-content:center;font-size:32px;font-weight:900;color:#fff;box-shadow:0 12px 34px rgba(0,0,0,.35);margin-bottom:14px;letter-spacing:-1px}
.brand h1{font-size:24px;font-weight:800;letter-spacing:-.3px}
.brand p{font-size:13.5px;color:var(--muted);line-height:1.8;margin-top:8px;max-width:360px}
.notice{background:rgba(14,165,233,.14);border-inline-start:3px solid var(--secondary);color:var(--text);font-size:12.5px;line-height:1.7;padding:10px 14px;border-radius:8px;margin-bottom:18px}
.error{background:rgba(239,68,68,.14);border:1px solid rgba(239,68,68,.5);color:#fecaca;font-size:13px;line-height:1.7;padding:12px 15px;border-radius:12px;margin-bottom:18px;text-align:start}
.panel{background:var(--surface);border:1px solid rgba(255,255,255,.08);border-radius:var(--radius);padding:26px 24px;box-shadow:0 24px 55px rgba(0,0,0,.35)}
.field-label{font-size:13px;font-weight:700;color:var(--muted);margin-bottom:10px;display:block}
.code-input{width:100%;background:rgba(0,0,0,.28);border:1.5px solid rgba(255,255,255,.14);border-radius:12px;padding:17px 18px;font-size:19px;font-weight:700;color:var(--text);text-align:center;letter-spacing:1.5px;outline:none;transition:.2s}
.code-input::placeholder{font-size:14px;font-weight:400;letter-spacing:0;color:var(--muted)}
.code-input:focus{border-color:var(--primary);box-shadow:0 0 0 4px rgba(0,194,209,.18)}
.submit{width:100%;margin-top:16px;border:none;border-radius:12px;padding:17px 20px;background:linear-gradient(135deg,var(--primary),var(--secondary));color:#04121c;font-size:16px;font-weight:800;cursor:pointer;box-shadow:0 10px 26px rgba(0,194,209,.25);transition:transform .15s,filter .15s}
.submit:hover{filter:brightness(1.08)}
.submit:active{transform:scale(.985)}
.meta{display:flex;justify-content:space-between;gap:10px;margin-top:22px;font-size:11.5px;color:var(--muted);direction:ltr}
.meta b{color:var(--text);font-family:monospace;font-weight:600}
.footer{text-align:center;margin-top:20px;font-size:12px;color:var(--muted);line-height:1.8}
{{CUSTOM_CSS}}
@media(max-width:360px){.panel{padding:20px 16px}.brand h1{font-size:21px}}
</style>
</head>
<body>
<div class="glow"></div>
<main class="wrap">
  <header class="brand">
    {{LOGO_BLOCK}}
    <h1>{{TITLE}}</h1>
    <p>{{WELCOME}}</p>
  </header>
  {{ANNOUNCEMENT_BLOCK}}
  {{ERROR_BLOCK}}
  <section class="panel">
    <form method="POST" action="{{ACTION_URL}}" autocomplete="off">
      <label class="field-label" for="voucher_code">رمز القسيمة / كلمة المرور</label>
      <input type="text" id="voucher_code" name="code" class="code-input" placeholder="{{PLACEHOLDER}}" required autofocus autocapitalize="characters" autocorrect="off" spellcheck="false">
      <button type="submit" class="submit">{{BUTTON_TEXT}}</button>
    </form>
    {{CLIENT_INFO_BLOCK}}
  </section>
  {{FOOTER_BLOCK}}
</main>
<script>{{CUSTOM_JS}}</script>
</body>
</html>"""
    }
}
