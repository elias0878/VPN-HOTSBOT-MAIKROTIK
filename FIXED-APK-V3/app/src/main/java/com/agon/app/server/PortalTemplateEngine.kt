package com.agon.app.server

import com.agon.app.model.ClientSession
import com.agon.app.model.LoginCustomization
import com.agon.app.model.PortalConfig
import com.agon.app.model.Voucher

/**
 * Arabic-first portal UI renderer.
 * V3: removes ALL package/sample cards from the login page and supports full customization
 * of the HTML/CSS/JS and every colour, text, direction and toggle via [LoginCustomization].
 */
object PortalTemplateEngine {

    internal fun esc(value: Any?): String = (value ?: "").toString()
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    fun renderLoginPage(
        config: PortalConfig,
        clientIp: String,
        customization: LoginCustomization,
        errorMessage: String? = null
    ): String {
        val template = if (customization.useCustomHtml && customization.customHtml.isNotBlank()) {
            customization.customHtml
        } else LoginCustomization.DEFAULT_ARABIC_LOGIN_HTML

        val faviconColor = customization.primaryColor
        val logoBlock = if (customization.showLogo) {
            """<div class="logo">${esc(customization.logoText)}</div>"""
        } else ""
        val announcementBlock = if (customization.announcementText.isNotBlank()) {
            """<div class="notice">${esc(customization.announcementText)}</div>"""
        } else ""
        val errorBlock = if (!errorMessage.isNullOrBlank()) {
            """<div class="error">${esc(errorMessage)}</div>"""
        } else ""
        val clientInfoBlock = if (customization.showClientInfo) {
            """<div class="meta"><span>IP العميل: <b>${esc(clientIp)}</b></span><span>البوابة: <b>${esc(config.gatewayIp)}</b></span></div>"""
        } else ""
        val footerBlock = if (customization.showFooter && customization.footerText.isNotBlank()) {
            """<footer class="footer">${esc(customization.footerText)}</footer>"""
        } else ""
        val customCss = if (customization.customCss.isNotBlank()) "<style>\n${customization.customCss}\n</style>" else ""
        val customJs = if (customization.customJs.isNotBlank()) "<script>\n${customization.customJs}\n</script>" else ""

        val dir = if (customization.direction.lowercase() == "ltr") "ltr" else "rtl"

        return template
            .replace("{{TITLE}}", esc(customization.title))
            .replace("{{COMPANY}}", esc(customization.companyName))
            .replace("{{WELCOME}}", esc(customization.welcomeMessage))
            .replace("{{CLIENT_IP}}", esc(clientIp))
            .replace("{{GATEWAY}}", esc(config.gatewayIp))
            .replace("{{ERROR}}", esc(errorMessage.orEmpty()))
            .replace("{{ERROR_BLOCK}}", errorBlock)
            .replace("{{ACTION_URL}}", "/login")
            .replace("{{BUTTON_TEXT}}", esc(customization.buttonText))
            .replace("{{PLACEHOLDER}}", esc(customization.codePlaceholder))
            .replace("{{FOOTER}}", esc(customization.footerText))
            .replace("{{FOOTER_BLOCK}}", footerBlock)
            .replace("{{LOGO}}", esc(customization.logoText))
            .replace("{{LOGO_BLOCK}}", logoBlock)
            .replace("{{ANNOUNCEMENT}}", esc(customization.announcementText))
            .replace("{{ANNOUNCEMENT_BLOCK}}", announcementBlock)
            .replace("{{CLIENT_INFO_BLOCK}}", clientInfoBlock)
            .replace("{{PRIMARY}}", sanitizeColor(customization.primaryColor))
            .replace("{{SECONDARY}}", sanitizeColor(customization.secondaryColor))
            .replace("{{BG}}", sanitizeColor(customization.backgroundColor))
            .replace("{{SURFACE}}", sanitizeColor(customization.surfaceColor))
            .replace("{{TEXT}}", sanitizeColor(customization.textColor))
            .replace("{{MUTED}}", sanitizeColor(customization.mutedColor))
            .replace("{{RADIUS}}", customization.borderRadius.coerceIn(0, 40).toString())
            .replace("{{DIR}}", dir)
            .replace("{{FONT}}", customization.fontFamily.ifBlank { "sans-serif" })
            .replace("{{FAVICON_COLOR}}", sanitizeColor(faviconColor))
            .replace("{{CUSTOM_CSS}}", customCss)
            .replace("{{CUSTOM_JS}}", customJs)
    }

    /** Only allow safe CSS colour literals to prevent breaking the stylesheet. */
    private fun sanitizeColor(value: String): String {
        val v = value.trim()
        return if (Regex("^#[0-9a-fA-F]{3,8}$").matches(v) ||
            Regex("^[a-zA-Z]{3,20}$").matches(v) ||
            Regex("^rgba?\\([0-9.,\\s%]+\\)$").matches(v)
        ) v else "#00C2D1"
    }

    fun renderStatusPage(config: PortalConfig, session: ClientSession, voucher: Voucher, c: LoginCustomization = LoginCustomization()): String {
        val usedPct = when {
            voucher.timeLimitMinutes <= 0 && voucher.dataLimitMb <= 0L -> 0
            voucher.timeLimitMinutes > 0 -> ((voucher.usedTimeSeconds * 100) / (voucher.timeLimitMinutes * 60L)).coerceIn(0, 100)
            else -> ((voucher.totalUsedBytes / (1024 * 1024) * 100) / voucher.dataLimitMb).coerceIn(0, 100)
        }.toInt()
        val timeRemain = voucher.remainingTimeSeconds?.let { "${it / 60} دقيقة" } ?: "غير محدود"
        val dataRemain = voucher.remainingDataMb?.let { "$it ميجابايت" } ?: "غير محدود"
        val downLimit = if (session.speedLimitDownKbps > 0) "${session.speedLimitDownKbps / 1024} ميجابت/ث" else "بدون قيد"
        val upLimit = if (session.speedLimitUpKbps > 0) "${session.speedLimitUpKbps / 1024} ميجابت/ث" else "بدون قيد"
        return """
<!DOCTYPE html>
<html lang="ar" dir="rtl"><head><meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>أنت متصل — ${esc(c.companyName)}</title>
<style>
*{box-sizing:border-box;margin:0;padding:0}
body{font-family:${c.fontFamily};background:radial-gradient(circle at 50% -10%,${c.primaryColor}33,transparent 55%),${c.backgroundColor};color:${c.textColor};min-height:100vh;display:flex;align-items:center;justify-content:center;padding:18px}
.box{width:100%;max-width:440px;background:${c.surfaceColor};border:1px solid ${c.primaryColor}44;border-radius:${c.borderRadius}px;padding:30px 26px;text-align:center;box-shadow:0 24px 55px rgba(0,0,0,.35)}
.ok{width:64px;height:64px;border-radius:50%;background:${c.primaryColor};color:#04121c;font-size:34px;font-weight:900;display:flex;align-items:center;justify-content:center;margin:0 auto 14px}
h1{font-size:22px;margin-bottom:6px}p.sub{color:${c.mutedColor};font-size:13px;line-height:1.8}
.rows{margin-top:24px;text-align:start}
.row{display:flex;justify-content:space-between;padding:11px 0;border-bottom:1px solid ${c.primaryColor}22;font-size:13px}
.row span{color:${c.mutedColor}}.row b{font-family:monospace;color:${c.textColor}}
.bar{height:8px;border-radius:8px;background:${c.backgroundColor};margin-top:16px;overflow:hidden}
.bar i{display:block;height:100%;width:$usedPct%;background:linear-gradient(90deg,${c.primaryColor},${c.secondaryColor})}
a.out{display:block;margin-top:24px;text-decoration:none;padding:14px;border-radius:12px;background:${c.primaryColor};color:#04121c;font-weight:800}
</style></head><body>
<div class="box">
  <div class="ok">✓</div>
  <h1>تم الاتصال بنجاح</h1>
  <p class="sub">مرحباً بك، جلسة الإنترنت الخاصة بك نشطة الآن</p>
  <div class="rows">
    <div class="row"><span>القسيمة</span><b>${esc(voucher.code)}</b></div>
    <div class="row"><span>الباقة</span><b>${esc(voucher.profileName)}</b></div>
    <div class="row"><span>الوقت المتبقي</span><b>${esc(timeRemain)}</b></div>
    <div class="row"><span>الحجم المتبقي</span><b>${esc(dataRemain)}</b></div>
    <div class="row"><span>سرعة التنزيل</span><b>${esc(downLimit)}</b></div>
    <div class="row"><span>سرعة الرفع</span><b>${esc(upLimit)}</b></div>
    <div class="row"><span>الاستهلاك</span><b>${voucher.totalUsedBytes / (1024 * 1024)} MB</b></div>
    <div class="row"><span>عنوانك</span><b>${esc(session.ipAddress)}</b></div>
  </div>
  <div class="bar"><i></i></div>
  <a class="out" href="/logout">تسجيل الخروج</a>
</div></body></html>
        """.trimIndent()
    }

    fun renderBlockedPage(clientIp: String, reason: String = "", c: LoginCustomization = LoginCustomization()): String {
        return """
<!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>تم الحظر</title>
<style>*{box-sizing:border-box;margin:0;padding:0}body{font-family:${c.fontFamily};background:${c.backgroundColor};color:${c.textColor};min-height:100vh;display:flex;align-items:center;justify-content:center;padding:20px}
.box{max-width:420px;background:${c.surfaceColor};border:1px solid #ef444488;border-radius:${c.borderRadius}px;padding:30px;text-align:center;line-height:1.9}
h1{color:#fca5a5;font-size:21px;margin-bottom:12px}p{color:${c.mutedColor};font-size:13.5px}code{color:${c.primaryColor}}</style></head><body>
<div class="box"><h1>تم حظر هذا الجهاز</h1><p>الجهاز <code>${esc(clientIp)}</code> محظور من قِبل مدير الشبكة.${if (reason.isNotBlank()) "<br/>السبب: ${esc(reason)}" else ""}<br/>للاستفسار تواصل مع الدعم الفني.</p></div>
</body></html>
        """.trimIndent()
    }
}
