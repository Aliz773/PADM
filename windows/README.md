# PADM for Windows

نسخه‌ی دسکتاپ PADM با WPF روی .NET 10؛ همان قابلیت‌های اصلی نسخه‌ی اندروید با
ظاهر و رفتار بومی ویندوز.

## پیش‌نیازها

- Windows 10 1809 یا جدیدتر (x64)
- Microsoft Edge WebView2 Runtime (روی ویندوز ۱۱ از پیش نصب است)
- برای ساخت: .NET SDK 10

## ساخت و اجرا

```powershell
# از ریشه‌ی مخزن
dotnet build windows\PADM.Windows.slnx -c Debug
dotnet run --project windows\src\Padm.App\Padm.App.csproj
```

## تست‌ها

```powershell
dotnet build windows\PADM.Windows.slnx -c Debug
dotnet run --project windows\tests\Padm.Smoke\Padm.Smoke.csproj --no-build
```

تست‌ها یک سرور محلی راه می‌اندازند و دانلود چندرشته‌ای، توقف/ادامه و بلاک‌کننده‌ی
تبلیغات را بررسی می‌کنند.

## انتشار تک‌فایلی

```powershell
dotnet publish windows\src\Padm.App\Padm.App.csproj -p:PublishProfile=win-x64
```

خروجی در `dist\windows\PADM.exe` ساخته می‌شود؛ self-contained است و به نصب
جداگانه‌ی .NET نیاز ندارد. فایل اجرایی نهایی با نام
`PADM-1.1.1-Windows-x64.exe` در پوشه‌ی `dist` قرار می‌گیرد.

## ساختار

| پروژه | توضیح |
| --- | --- |
| `src/Padm.Core` | موتور دانلود چندرشته‌ای، مدل‌ها، ذخیره‌سازی JSON و بلاک‌کننده‌ی تبلیغات |
| `src/Padm.App` | رابط WPF، مرورگر WebView2، تم/زبان، سینی سیستم و به‌روزرسانی |
| `tests/Padm.Smoke` | تست‌های سرتاسری موتور دانلود |

## داده‌های برنامه

در `%LOCALAPPDATA%\PADM` ذخیره می‌شود:

- `settings.json` — تنظیمات
- `downloads.json` — فهرست دانلودها
- `browser.json` — تب‌ها، بوکمارک‌ها و تاریخچه
- `WebView2` — پروفایل مرورگر

## نکته‌ها

- برای اجرای نسخه‌ی Debug باید `DOTNET_ROOT` به SDK نصب‌شده اشاره کند؛ نسخه‌ی
  published این نیاز را ندارد.
- بستن پنجره با تنظیم «بستن به سینی» برنامه را در سینی نگه می‌دارد؛ خروج کامل از
  منوی سینی انجام می‌شود.
- اجرای دوباره‌ی برنامه هنگام باز بودن آن، پنجره‌ی موجود را فعال می‌کند.
- برای انتشار در GitHub، فایل `dist\PADM-1.1.1-Windows-x64.exe` را به همان
  Release نسخه‌ی 1.1.1 اضافه کنید تا بررسی به‌روزرسانی ویندوز آن را پیدا کند.
