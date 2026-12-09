using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Threading;
using Microsoft.Win32;

namespace BuildBoxInstaller
{
    public partial class MainWindow : Window
    {
        private readonly bool _uninstallMode;
        private readonly string _appVersion;
        private CancellationTokenSource? _installCts;
        private readonly DispatcherTimer _slideTimer;
        private int _slideIndex = 0;
        private string _lastErrorDetails = string.Empty;

        private readonly (string Icon, string Title, string Desc)[] _slides = new[]
        {
            ("M13,2L4,14H11L10,22L20,10H13L13,2Z", "ابنِ بسرعة فائقة", "ارفع مجلد مشروعك أو ملف ZIP ودع السحابة تتولى تجهيز تطبيقات Android و Windows دون إعدادات محلية معقدة."),
            ("M4,4H10V10H4V4ZM14,4H20V10H14V4ZM4,14H10V20H4V14ZM14,14H20V20H14V14Z", "قوالب جاهزة", "مسارات بناء مجهزة تلقائياً لـ Debug APK و Release APK الموقّع وحزم Windows EXE ومواقع GitHub Pages."),
            ("M12,3V12M12,12L8,8M12,12L16,8M4,17V19A2,2 0 0,0 6,21H18A2,2 0 0,0 20,19V17", "تحديثات تلقائية", "احصل على أحدث الميزات وتحسينات الأداء وتحليل الأخطاء بالذكاء الاصطناعي فور صدورها.")
        };

        public MainWindow(bool uninstallMode = false)
        {
            InitializeComponent();
            _uninstallMode = uninstallMode;

            var ver = Assembly.GetExecutingAssembly().GetName().Version;
            _appVersion = ver != null ? $"v{ver.Major}.{ver.Minor}.{ver.Build}" : "v2.0.0";
            VersionBadgeWelcome.Text = _appVersion;
            VersionBadgeFinished.Text = _appVersion;

            var defaultDir = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "BuildBox"
            );
            InstallPathBox.Text = defaultDir;

            _slideTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(3.8) };
            _slideTimer.Tick += (_, _) => SetSlide((_slideIndex + 1) % _slides.Length);

            StartAmbientAnimations();

            if (_uninstallMode)
            {
                ShowView(ViewUninstall);
            }
            else
            {
                ShowView(ViewWelcome);
            }
        }

        private void StartAmbientAnimations()
        {
            var floatAnim = new DoubleAnimation(-4, 4, TimeSpan.FromSeconds(2.6))
            {
                AutoReverse = true,
                RepeatBehavior = RepeatBehavior.Forever,
                EasingFunction = new SineEase { EasingMode = EasingMode.EaseInOut }
            };
            LogoFloatTransform.BeginAnimation(TranslateTransform.YProperty, floatAnim);
        }

        private void ShowView(UIElement target)
        {
            ViewWelcome.Visibility = Visibility.Collapsed;
            ViewAdvanced.Visibility = Visibility.Collapsed;
            ViewTerms.Visibility = Visibility.Collapsed;
            ViewInstalling.Visibility = Visibility.Collapsed;
            ViewFinished.Visibility = Visibility.Collapsed;
            ViewError.Visibility = Visibility.Collapsed;
            ViewUninstall.Visibility = Visibility.Collapsed;

            target.Visibility = Visibility.Visible;
            target.Opacity = 0;
            var fade = new DoubleAnimation(0, 1, TimeSpan.FromMilliseconds(220));
            target.BeginAnimation(OpacityProperty, fade);

            if (target == ViewInstalling) _slideTimer.Start();
            else _slideTimer.Stop();
        }

        private void Window_MouseLeftButtonDown(object sender, MouseButtonEventArgs e)
        {
            if (e.ChangedButton == MouseButton.Left && e.ButtonState == MouseButtonState.Pressed)
            {
                try { DragMove(); } catch { }
            }
        }

        private void Minimize_Click(object sender, RoutedEventArgs e) => WindowState = WindowState.Minimized;
        private void Close_Click(object sender, RoutedEventArgs e) => Close();

        private void GoAdvanced_Click(object sender, RoutedEventArgs e) => ShowView(ViewAdvanced);
        private void GoTerms_Click(object sender, RoutedEventArgs e) => ShowView(ViewTerms);
        private void BackWelcome_Click(object sender, RoutedEventArgs e) => ShowView(ViewWelcome);

        private void TermsCheck_Changed(object sender, RoutedEventArgs e)
        {
            if (TermsContinueBtn != null && TermsAgreeBox != null)
            {
                TermsContinueBtn.IsEnabled = TermsAgreeBox.IsChecked == true;
            }
        }

        private void BrowseFolder_Click(object sender, RoutedEventArgs e)
        {
            using var dlg = new System.Windows.Forms.FolderBrowserDialog
            {
                Description = "اختر مجلد تثبيت BuildBox",
                SelectedPath = Directory.Exists(InstallPathBox.Text) ? InstallPathBox.Text : Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData)
            };
            if (dlg.ShowDialog() == System.Windows.Forms.DialogResult.OK)
            {
                var p = dlg.SelectedPath;
                if (!p.EndsWith("BuildBox", StringComparison.OrdinalIgnoreCase))
                    p = Path.Combine(p, "BuildBox");
                InstallPathBox.Text = p;
            }
        }

        private void SlideDot_Click(object sender, RoutedEventArgs e)
        {
            if (sender is System.Windows.Controls.Button btn && int.TryParse(btn.Tag?.ToString(), out int idx))
            {
                SetSlide(idx);
            }
        }

        private void SetSlide(int idx)
        {
            _slideIndex = idx;
            var s = _slides[idx];
            SlideIconPath.Data = Geometry.Parse(s.Icon);
            SlideTitleText.Text = s.Title;
            SlideDescText.Text = s.Desc;

            var grad = (System.Windows.Media.Brush)System.Windows.Application.Current.Resources["BrandGradient"];
            var muted = new SolidColorBrush((System.Windows.Media.Color)ColorConverter.ConvertFromString("#323952"));

            Dot0.Width = idx == 0 ? 24 : 8; Dot0.Background = idx == 0 ? grad : muted;
            Dot1.Width = idx == 1 ? 24 : 8; Dot1.Background = idx == 1 ? grad : muted;
            Dot2.Width = idx == 2 ? 24 : 8; Dot2.Background = idx == 2 ? grad : muted;
        }

        private async void StartInstall_Click(object sender, RoutedEventArgs e)
        {
            ShowView(ViewInstalling);
            SetProgress(0, "جارٍ التحضير للتثبيت...");

            _installCts?.Cancel();
            _installCts = new CancellationTokenSource();
            var ct = _installCts.Token;

            string targetDir = InstallPathBox.Text.Trim();
            bool addDesktop = ToggleDesktop.IsChecked == true;
            bool addStartMenu = ToggleStartMenu.IsChecked == true;
            bool addStartup = ToggleStartup.IsChecked == true;

            try
            {
                await Task.Run(() => RunInstallation(targetDir, addDesktop, addStartMenu, addStartup, ct), ct);
                SetProgress(100, "اكتمل التثبيت!");
                await Task.Delay(350);
                ShowView(ViewFinished);
            }
            catch (OperationCanceledException)
            {
                ShowView(ViewWelcome);
            }
            catch (Exception ex)
            {
                _lastErrorDetails = ex.ToString();
                ErrorMessageText.Text = ex.Message;
                ErrorCodeText.Text = $"Error Code: 0x{ex.HResult:X8}";
                ShowView(ViewError);
            }
        }

        private void CancelInstall_Click(object sender, RoutedEventArgs e)
        {
            _installCts?.Cancel();
        }

        private void SetProgress(int pct, string status)
        {
            Dispatcher.Invoke(() =>
            {
                InstallPercentText.Text = $"{pct}%";
                InstallStatusText.Text = status;
                double maxW = Math.Max(600, ActualWidth - 64);
                InstallProgressFill.Width = maxW * (Math.Clamp(pct, 0, 100) / 100.0);
            });
        }

        private void RunInstallation(string targetDir, bool addDesktop, bool addStartMenu, bool addStartup, CancellationToken ct)
        {
            SetProgress(5, "جارٍ التحقق من العمليات الجارية...");
            foreach (var proc in Process.GetProcessesByName("BuildBox"))
            {
                try { proc.Kill(); proc.WaitForExit(3000); } catch { }
            }

            Directory.CreateDirectory(targetDir);

            using var stream = Assembly.GetExecutingAssembly().GetManifestResourceStream("BuildBoxPayload.zip")
                ?? throw new InvalidOperationException("لم يتم العثور على حزمة التطبيق المدمجة داخل المثبت.");

            using var archive = new ZipArchive(stream, ZipArchiveMode.Read);
            int total = Math.Max(1, archive.Entries.Count);
            int done = 0;

            SetProgress(10, "جارٍ فك الملفات ونسخها...");
            foreach (var entry in archive.Entries)
            {
                ct.ThrowIfCancellationRequested();
                string destPath = Path.GetFullPath(Path.Combine(targetDir, entry.FullName));
                if (!destPath.StartsWith(Path.GetFullPath(targetDir), StringComparison.OrdinalIgnoreCase))
                    continue;

                if (string.IsNullOrEmpty(entry.Name))
                {
                    Directory.CreateDirectory(destPath);
                }
                else
                {
                    Directory.CreateDirectory(Path.GetDirectoryName(destPath)!);
                    entry.ExtractToFile(destPath, overwrite: true);
                }

                done++;
                if (done % 5 == 0 || done == total)
                {
                    int pct = 10 + (int)(done * 72.0 / total);
                    SetProgress(pct, "جارٍ نسخ الملفات والتسجيل في النظام...");
                }
            }

            SetProgress(86, "جارٍ تثبيت أداة إلغاء التثبيت...");
            string selfExe = Process.GetCurrentProcess().MainModule?.FileName ?? Environment.ProcessPath ?? "";
            string uninstallExe = Path.Combine(targetDir, "Uninstall.exe");
            if (!string.IsNullOrEmpty(selfExe) && File.Exists(selfExe))
            {
                File.Copy(selfExe, uninstallExe, overwrite: true);
            }

            SetProgress(92, "جارٍ إنشاء الاختصارات...");
            string appExe = Path.Combine(targetDir, "BuildBox.exe");
            if (addDesktop)
            {
                string desktopLnk = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "BuildBox Desktop.lnk");
                CreateShortcut(desktopLnk, appExe, "BuildBox Desktop");
            }
            if (addStartMenu)
            {
                string smDir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "BuildBox Desktop");
                Directory.CreateDirectory(smDir);
                CreateShortcut(Path.Combine(smDir, "BuildBox Desktop.lnk"), appExe, "BuildBox Desktop");
                CreateShortcut(Path.Combine(smDir, "Uninstall BuildBox Desktop.lnk"), uninstallExe, "إلغاء تثبيت BuildBox", "--uninstall");
            }

            using (var runKey = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Run", writable: true))
            {
                if (addStartup) runKey?.SetValue("BuildBoxDesktop", $"\"{appExe}\"");
                else runKey?.DeleteValue("BuildBoxDesktop", throwOnMissingValue: false);
            }

            SetProgress(97, "جارٍ تسجيل التطبيق في Windows...");
            using (var uninstKey = Registry.CurrentUser.CreateSubKey(@"Software\Microsoft\Windows\CurrentVersion\Uninstall\BuildBoxDesktop"))
            {
                uninstKey.SetValue("DisplayName", "BuildBox Desktop");
                uninstKey.SetValue("DisplayVersion", _appVersion.TrimStart('v'));
                uninstKey.SetValue("Publisher", "BuildBox");
                uninstKey.SetValue("DisplayIcon", appExe);
                uninstKey.SetValue("InstallLocation", targetDir);
                uninstKey.SetValue("UninstallString", $"\"{uninstallExe}\" --uninstall");
                uninstKey.SetValue("NoModify", 1, RegistryValueKind.DWord);
                uninstKey.SetValue("NoRepair", 1, RegistryValueKind.DWord);
            }
        }

        private static void CreateShortcut(string shortcutPath, string targetExe, string description, string args = "")
        {
            var shellType = Type.GetTypeFromProgID("WScript.Shell");
            if (shellType == null) return;
            dynamic shell = Activator.CreateInstance(shellType)!;
            dynamic sc = shell.CreateShortcut(shortcutPath);
            sc.TargetPath = targetExe;
            sc.Arguments = args;
            sc.WorkingDirectory = Path.GetDirectoryName(targetExe);
            sc.IconLocation = targetExe + ",0";
            sc.Description = description;
            sc.Save();
        }

        private void LaunchApp_Click(object sender, RoutedEventArgs e)
        {
            try
            {
                string appExe = Path.Combine(InstallPathBox.Text.Trim(), "BuildBox.exe");
                if (File.Exists(appExe))
                {
                    Process.Start(new ProcessStartInfo(appExe) { UseShellExecute = true });
                }
            }
            catch { }
            Close();
        }

        private void CopyError_Click(object sender, RoutedEventArgs e)
        {
            try
            {
                System.Windows.Clipboard.SetText(string.IsNullOrEmpty(_lastErrorDetails) ? ErrorMessageText.Text : _lastErrorDetails);
                CopyErrorLabel.Text = "تم النسخ ✓";
            }
            catch { }
        }

        private void PerformUninstall_Click(object sender, RoutedEventArgs e)
        {
            bool deleteData = DeleteAppDataBox.IsChecked == true;
            try
            {
                foreach (var proc in Process.GetProcessesByName("BuildBox"))
                {
                    try { proc.Kill(); proc.WaitForExit(3000); } catch { }
                }

                string? installDir = null;
                using (var key = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Uninstall\BuildBoxDesktop"))
                {
                    installDir = key?.GetValue("InstallLocation")?.ToString();
                }

                if (string.IsNullOrEmpty(installDir))
                {
                    installDir = Path.GetDirectoryName(Process.GetCurrentProcess().MainModule?.FileName ?? "");
                }

                // Remove shortcuts
                string desktopLnk = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "BuildBox Desktop.lnk");
                if (File.Exists(desktopLnk)) File.Delete(desktopLnk);

                string smDir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), "BuildBox Desktop");
                if (Directory.Exists(smDir)) Directory.Delete(smDir, recursive: true);

                using (var runKey = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Run", writable: true))
                    runKey?.DeleteValue("BuildBoxDesktop", throwOnMissingValue: false);

                Registry.CurrentUser.DeleteSubKeyTree(@"Software\Microsoft\Windows\CurrentVersion\Uninstall\BuildBoxDesktop", throwOnMissingSubKey: false);

                if (deleteData)
                {
                    string dataDir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), ".buildbox-desktop");
                    if (Directory.Exists(dataDir)) Directory.Delete(dataDir, recursive: true);
                }

                if (!string.IsNullOrEmpty(installDir) && Directory.Exists(installDir))
                {
                    // Schedule self-deletion after exit
                    Process.Start(new ProcessStartInfo("cmd.exe", $"/c timeout /t 2 /nobreak >nul & rmdir /s /q \"{installDir}\"")
                    {
                        CreateNoWindow = true,
                        UseShellExecute = false
                    });
                }
            }
            catch { }

            UninstallConfirmPanel.Visibility = Visibility.Collapsed;
            UninstallDonePanel.Visibility = Visibility.Visible;
        }
    }
}
