#!/usr/bin/env python3
"""Tutorial / announcement images for release 10.0.3 (57).

Each card is an HTML page rendered by headless Chrome (Arabic shaping comes from the browser),
with the app's Noto Sans Arabic font, its brand colours and a phone screenshot from screens/.

    python3 docs/release/10.0.3/make_tutorial_images.py   # writes tutorial/*.png (1080x1350)
"""
import html, os, shutil, subprocess, tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
ANDROID = HERE.parents[2]
FONTS = ANDROID / "app/src/main/res/font"
BRAND = ANDROID.parent / "backend/public/brand/web"
SCREENS, OUT = HERE / "screens", HERE / "tutorial"
CHROME = shutil.which("google-chrome") or "/snap/bin/brave"
W, H = 1080, 1350

CSS = f"""
@font-face {{ font-family: N; src: url("{FONTS}/noto_sans_arabic_regular.ttf"); font-weight: 400; }}
@font-face {{ font-family: N; src: url("{FONTS}/noto_sans_arabic_semibold.ttf"); font-weight: 600; }}
@font-face {{ font-family: N; src: url("{FONTS}/noto_sans_arabic_black.ttf"); font-weight: 900; }}
:root {{ --forest:#0B3727; --green:#0E6648; --gold:#C48A34; --sun:#E2B866; --cream:#F4ECD9; }}
* {{ box-sizing: border-box; margin: 0; }}
html, body {{ width: {W}px; height: {H}px; overflow: hidden; }}
body {{ font-family: N, sans-serif; direction: rtl; color: var(--cream); position: relative;
       background: radial-gradient(120% 80% at 85% 0%, #17583F 0%, var(--forest) 50%, #061F15 100%); }}
.scene {{ position:absolute; inset:0; background:url("{BRAND}/scene.jpg") center/cover; opacity:.12; }}
.top {{ position:absolute; top:70px; right:70px; left:70px; }}
.step {{ display:inline-block; background:var(--sun); color:var(--forest); font-weight:900; font-size:30px;
        border-radius:999px; padding:6px 26px; margin-bottom:18px; }}
h1 {{ font-weight:900; font-size:66px; line-height:1.25; }}
p {{ font-weight:600; font-size:33px; line-height:1.6; color:var(--sun); margin-top:14px; }}
ul {{ list-style:none; padding:0; margin-top:18px; }}
li {{ font-size:31px; font-weight:600; line-height:1.55; margin:6px 0; }}
li b {{ color:var(--sun); }}
.phone {{ position:absolute; bottom:-180px; width:520px; background:#111; border-radius:64px; padding:14px;
          box-shadow:0 30px 80px rgb(0 0 0 / .5); }}
.phone img {{ display:block; width:100%; border-radius:52px; }}
.left {{ left:70px; }} .center {{ left:50%; transform:translateX(-50%); }}
.two .phone {{ width:440px; }} .two .a {{ left:70px; bottom:-260px; transform:rotate(-4deg); }}
.two .b {{ left:560px; bottom:-150px; transform:rotate(3deg); }}
.brand {{ position:absolute; bottom:50px; right:70px; display:flex; gap:16px; align-items:center;
          font-weight:900; font-size:32px; }}
.brand img {{ width:72px; }}
.cta {{ display:inline-block; margin-top:30px; background:var(--cream); color:var(--forest);
        font-weight:900; font-size:28px; border-radius:999px; padding:12px 30px; }}
"""

def page(step, title, sub=None, bullets=(), shots=(), layout="left"):
    b = "".join(f"<li>{x}</li>" for x in bullets)
    s = html.escape(sub) if sub else ""
    if len(shots) == 2:
        ph = (f'<div class="two"><div class="phone a"><img src="{SCREENS/shots[0]}"></div>'
              f'<div class="phone b"><img src="{SCREENS/shots[1]}"></div></div>')
    else:
        ph = f'<div class="phone {layout}"><img src="{SCREENS/shots[0]}"></div>'
    narrow = 'style="left:640px"' if len(shots) == 1 and layout == "left" else ""
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>{CSS}</style></head><body>
<div class="scene"></div>{ph}
<div class="top" {narrow}>{f'<span class="step">{step}</span>' if step else ''}<h1>{title}</h1>
{f'<p>{s}</p>' if s else ''}<ul>{b}</ul><span class="cta">حدّث التطبيق من جوجل بلاي</span></div>
<div class="brand"><img src="{BRAND}/mark-light.png">أجهور الكبرى</div>
</body></html>"""

CARDS = [
    ("00_cover", page("تحديث جديد", "أكبر تحديث لتطبيق أجهور الكبرى", "كل خدمات البلد في إيدك",
        ["• سوق أجهور", "• منيو مطاعم البلد", "• أرقام الطوارئ", "• مواعيد الشغل"], ["p01_home.png"])),
    ("01_food", page("جديد", "منيو مطاعم البلد في جيبك",
        "من الصفحة الرئيسية دوس «توصيل أكل»", ["اختار المطعم", "شوف الأصناف والأسعار", "الطلب من التطبيق قريب جدًا"], ["p09_food_menu.png"])),
    ("02_emergency", page("جديد", "أرقام الطوارئ بلمسة",
        "الإسعاف والنجدة والمطافي وكل أرقام طوخ والقليوبية", ["دوس على الرقم يتصل على طول", "دوّر بالاسم أو الرقم", "اضغط مطوّل تنسخ الرقم"], ["p10_emergency.png"])),
    ("03_firm", page("جديد", "اعرف المكان قبل ما تروح",
        None, ["<b>✓</b> علامة التوثيق للأماكن الموثوقة", "<b>☎</b> اتصال وواتساب بلمسة", "<b>⌖</b> الطريق على الخريطة"], ["p06_firm.png"])),
    ("04_add_firm_1", page("خطوة ١", "ضيف محلك ببلاش",
        "دوس على زرار ＋ اللي في النص تحت", ["اختار «إضافة منشأة»", "اكتب الاسم والقسم والتليفون"], ["t01_add_sheet.png", "t02_firm_form.png"])),
    ("05_add_firm_2", page("خطوة ٢", "حدد مواعيد الشغل",
        "فعّل «حدد مواعيد الفتح والقفل»", ["اختار الأيام والساعات", "ممكن فترتين في اليوم أو ٢٤ ساعة", "التطبيق يكتب «مفتوح» أو «مقفول» لوحده"], ["t03_hours.png"])),
    ("06_add_firm_3", page("خطوة ٣", "حط مكانك على الخريطة",
        "دوس «مكاني الحالي» أو «حدد على الخريطة»", ["اسحب الدبوس لحد المكان", "شوف البلد بالقمر الصناعي", "دوس «ثبّت المكان ده» وبعدين «حفظ»"], ["t04_map_satellite.png"])),
    ("07_add_firm_4", page("خطوة ٤", "وخلاص! محلك اتبعت",
        "الإدارة بتراجعه ويوصلك إشعار أول ما يتنشر", ["تقدر تعدّله أو تحذفه في أي وقت", "من «حسابي» ← «منشآتي»"], ["t05_owner_firm.png"])),
    ("08_market", page("جديد", "سوق أجهور: بيع واشتري جوه البلد",
        "دوس ＋ ← «اعرض حاجة للبيع»", ["لحد ٥ صور", "اكتب السعر أو «قابل للتفاوض» أو «ببلاش»", "تابع إعلاناتك من «إعلاناتي»"], ["t06_listing_form.png"])),
    ("09_support", page(None, "التطبيق مجاني وهيفضل مجاني",
        "ولو حابب تدعمنا، الدعم اختياري خالص", ["إنستاباي أو فودافون كاش", "من زرار «ادعم التطبيق» جنب الجرس"], ["p11_support.png"])),
]

def render(name, doc):
    with tempfile.TemporaryDirectory() as tmp:
        f = Path(tmp) / "c.html"; f.write_text(doc, encoding="utf-8")
        out = OUT / f"{name}.png"
        subprocess.run([CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--allow-file-access-from-files",
                        f"--window-size={W},{H}", f"--screenshot={out}", f"file://{f}"], check=True,
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        print(out.name)

if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    for name, doc in CARDS:
        render(name, doc)
