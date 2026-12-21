package com.heroes.gpt;

/**
 * نظام تصميم موحّد يُحقن في كل مشروع يولّده التطبيق:
 * أسطح زجاجية ثلاثية الأبعاد · تدرّجات متحركة · أيقونات · ظلال متعددة الطبقات.
 */
final class DesignSystem {

    private DesignSystem() { }

    /** تعليمات تصميم تُضاف إلى سياق البناء. */
    static String brief() {
        return "قواعد التصميم الإلزامية لكل واجهة تُنتجها (ويب أو موبايل):\n"
                + "1) أسطح 3D: كل بطاقة لها تدرّج خطي + ظل مزدوج (خارجي ناعم + داخلي فاتح) + حدود 1px بشفافية 12%.\n"
                + "2) عمق: استخدم transform: perspective(900px) rotateX(6deg) عند التمرير أو الدخول، وانتقل بسلاسة 220ms ease-out.\n"
                + "3) ألوان: لوحة داكنة أساسها #0B1020 مع لمسات بنفسجي #7C5CFF · تركوازي #22D3EE · ذهبي #F5B93E — تدرّج بينها في الأزرار.\n"
                + "4) أيقونات: SVG أو إيموجي داخل مربع 44×44 بزوايا 14px وتدرّج خفيف، وليس أيقونة عارية.\n"
                + "5) حركة: hover/tap يرفع العنصر 2px ويكبّر الظل؛ دخول العناصر بـfade+translateY(8px) متتابع 40ms.\n"
                + "6) حواف: زوايا 18-24px للبطاقات · 999px للأزرار · 12px للحقول.\n"
                + "7) الخط: عربي واضح (Noto Kufi/Cairo) بأحجام 13/15/20/28px وأوزان 400/600/700.\n"
                + "8) لا تستخدم ألوانًا رمادية مسطحة ولا حدودًا سميكة ولا ظلالًا قاسية — العمق من التدرّج والظل الناعم فقط.\n"
                + "9) الوضع الليلي افتراضي، مع تباين AA على الأقل.\n"
                + "10) الأداء: تجنّب الحركة المستمرة الثقيلة؛ استخدم transform/opacity فقط، واحترم prefers-reduced-motion.\n";
    }

    /** ورقة أنماط جاهزة تُدرج في أي HTML مولّد. */
    static String css() {
        return "<style id='heroes-design'>\n"
                + ":root{--bg:#0B1020;--s1:#131A2E;--s2:#1B2440;--v:#7C5CFF;--c:#22D3EE;--g:#F5B93E;--t:#E8ECF8;--d:#9AA6C4}\n"
                + "*{box-sizing:border-box}\n"
                + "body{margin:0;background:radial-gradient(1200px 600px at 20% -10%,#1B2440 0%,#0B1020 60%);color:var(--t);"
                + "font-family:'Noto Kufi Arabic','Cairo',system-ui,sans-serif}\n"
                + ".card{position:relative;border-radius:20px;padding:16px;background:linear-gradient(145deg,#1B2440,#131A2E);"
                + "border:1px solid rgba(255,255,255,.12);box-shadow:0 10px 30px rgba(0,0,0,.45),inset 0 1px 0 rgba(255,255,255,.08);"
                + "transition:transform .22s ease-out,box-shadow .22s ease-out}\n"
                + ".card:hover,.card:active{transform:translateY(-2px) perspective(900px) rotateX(4deg);"
                + "box-shadow:0 18px 40px rgba(0,0,0,.55),inset 0 1px 0 rgba(255,255,255,.12)}\n"
                + ".btn{border:0;border-radius:999px;padding:12px 20px;font-weight:700;color:#fff;cursor:pointer;"
                + "background:linear-gradient(135deg,var(--v),var(--c));box-shadow:0 8px 22px rgba(124,92,255,.35),"
                + "inset 0 1px 0 rgba(255,255,255,.25);transition:transform .18s ease-out,box-shadow .18s ease-out}\n"
                + ".btn:hover{transform:translateY(-2px);box-shadow:0 12px 28px rgba(34,211,238,.4)}\n"
                + ".btn.gold{background:linear-gradient(135deg,var(--g),#FF8A3D);box-shadow:0 8px 22px rgba(245,185,62,.32)}\n"
                + ".icon{display:inline-flex;align-items:center;justify-content:center;width:44px;height:44px;border-radius:14px;"
                + "background:linear-gradient(145deg,rgba(124,92,255,.35),rgba(34,211,238,.22));"
                + "border:1px solid rgba(255,255,255,.14);box-shadow:inset 0 1px 0 rgba(255,255,255,.18)}\n"
                + "input,textarea,select{border-radius:12px;padding:12px 14px;background:#0F1730;color:var(--t);"
                + "border:1px solid rgba(255,255,255,.14);outline:none}\n"
                + "input:focus,textarea:focus{border-color:var(--c);box-shadow:0 0 0 3px rgba(34,211,238,.18)}\n"
                + ".rise{animation:rise .35s ease-out both}\n"
                + "@keyframes rise{from{opacity:0;transform:translateY(8px)}to{opacity:1;transform:none}}\n"
                + "@media (prefers-reduced-motion:reduce){*{animation:none!important;transition:none!important}}\n"
                + "</style>\n";
    }
}
