# سپهرموتور مدیریت (Android)

اپلیکیشن اندروید پنل مدیریت سپهرموتور — Trusted Web Activity ساخته‌شده از PWA سایت `https://spmotor.ir/admin`.

## امکانات
- نمایش پنل مدیریت سایت با تجربهٔ تمام‌صفحه و بدون نوار آدرس
- نوتیفیکیشن Web Push برای **سفارش جدید** و **پیام جدید گفتگوی آنلاین** (از طریق Chrome delegation)
- بروزرسانی خودکار: اپ در هر اجرا آخرین Release گیت‌هاب را بررسی می‌کند و در صورت وجود نسخه جدید، دانلود و نصب را پیشنهاد می‌دهد
- ساخته‌شده با Bubblewrap/Trusted Web Activity

## نصب روی اندروید
از صفحهٔ Releases آخرین فایل APK را دانلود و روی گوشی نصب کنید. (اجازهٔ نصب از منابع ناشناس را برای مرورگر/مدیر فایل فعال کنید.)

## ساختار
- `app/` پروژهٔ اندروید (Java، androidbrowserhelper 2.8.0)
- `.github/workflows/build.yml` بیلد و انتشار خودکار APK با GitHub Actions
- `twa-manifest.json` تنظیمات Bubblewrap

## نسخه‌دهی
هر push به شاخهٔ `main` یک Release جدید با versionName `1.0.<run_number>` می‌سازد.

## Asset Links
فایل `assetlinks.json` باید روی `https://spmotor.ir/.well-known/assetlinks.json` قرار گیرد (با SHA-256 کلید امضا).