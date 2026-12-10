using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Text;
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
        private readonly bool _silentMode;
        private readonly bool _autoLaunch;
        private readonly string _appVersion;
        private readonly long _requiredBytes;
        private CancellationTokenSource? _installCts;
        private readonly DispatcherTimer _slideTimer;
        private int _slideIndex = 0;
        private string _lastErrorDetails = string.Empty;
        private readonly StringBuilder _logBuilder = new StringBuilder();
        private UIElement? _currentView;

        private readonly (string Icon, string Title, string Desc)[] _slides = new[]
        {
            ("M13,2L4,14H11L10,22L20,10H13L13,2Z", "Native Multi-Agent Harness", "Drive Antigravity CLI, Codex CLI, and OpenCode CLI over bidirectional ACP with live tool streaming."),
            ("M4,4H10V10H4V4ZM14,4H20V10H14V4ZM4,14H10V20H4V14ZM14,14H20V20H14V14Z", "Interactive Approvals & Auto-Heal", "Approve file edits and shell commands safely, then push and auto-fix GitHub Actions build failures."),
            ("M12,3V12M12,12L8,8M12,12L16,8M4,17V19A2,2 0 0,0 6,21H18A2,2 0 0,0 20,19V17", "Cloud Builds & Releases", "Package Android APKs, Windows EXEs, and GitHub Pages with seamless automatic updates.")
        };

        public MainWindow(bool uninstallMode = false, bool silentMode = false, string? customDir = null, bool autoLaunch = false)
        {
            InitializeComponent();
            _uninstallMode = uninstallMode;
            _silentMode = silentMode;
            _autoLaunch = autoLaunch;

            var ver = Assembly.GetExecutingAssembly().GetName().Version;
            _appVersion = ver != null ? $"v{ver.Major}.{ver.Minor}.{ver.Build}" : "v2.2.0";
            VersionBadgeWelcome.Text = _appVersion;
            VersionBadgeFinished.Text = _appVersion;

            _requiredBytes = ComputePayloadUncompressedSize();
            var (existingLoc, existingVer) = GetExistingInstallInfo();

            string defaultDir = !string.IsNullOrWhiteSpace(customDir)
                ? customDir
                : (existingLoc ?? Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    "BuildBox"
                ));

            InstallPathBox.Text = defaultDir;
            InstallPathBox.TextChanged += (_, _) => UpdateSpaceInfo();
            UpdateSpaceInfo();

            if (!string.IsNullOrWhiteSpace(existingVer) && !string.IsNullOrWhiteSpace(existingLoc) && Directory.Exists(existingLoc))
            {
                UpgradeBadge.Visibility = Visibility.Visible;
                bool same = string.Equals($"v{existingVer.TrimStart('v')}", _appVersion, StringComparison.OrdinalIgnoreCase);
                UpgradeBadgeText.Text = same
                    ? $"Installed: v{existingVer.TrimStart('v')} (Reinstall / Repair)"
                    : $"Updating from v{existingVer.TrimStart('v')} to {_appVersion}";
                WelcomeInstallBtnText.Text = same ? "Reinstall" : "Update Now";
            }

            _slideTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(3.8) };
            _slideTimer.Tick += (_, _) => SetSlide((_slideIndex + 1) % _slides.Length);

            if (!_silentMode)
            {
                StartAmbientAnimations();
                ShowView(_uninstallMode ? ViewUninstall : ViewWelcome);
            }
        }

        private static (string? Location, string? Version) GetExistingInstallInfo()
        {
            try
            {
                using var key = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Uninstall\BuildBoxDesktop");
                return (key?.GetValue("InstallLocation")?.ToString(), key?.GetValue("DisplayVersion")?.ToString());
            }
            catch
            {
                return (null, null);
            }
        }

        private static Stream? GetPayloadStream()
        {
            var asm = Assembly.GetExecutingAssembly();
            var direct = asm.GetManifestResourceStream("BuildBoxPayload.zip");
            if (direct != null) return direct;
            foreach (var name in asm.GetManifestResourceNames())
            {
                if (name.EndsWith("BuildBoxPayload.zip", StringComparison.OrdinalIgnoreCase))
                {
                    return asm.GetManifestResourceStream(name);
                }
            }
            return null;
        }

        private static long ComputePayloadUncompressedSize()
        {
            try
            {
                using var stream = GetPayloadStream();
                if (stream == null) return 142L * 1024 * 1024;
                using var archive = new ZipArchive(stream, ZipArchiveMode.Read);
                long sum = 0;
                foreach (var entry in archive.Entries) sum += entry.Length;
                return sum > 0 ? sum : 142L * 1024 * 1024;
            }
            catch
            {
                return 142L * 1024 * 1024;
            }
        }

        private void UpdateSpaceInfo()
        {
            double reqMb = _requiredBytes / (1024.0 * 1024.0);
            string freeText = "";
            try
            {
                string root = Path.GetPathRoot(Path.GetFullPath(InstallPathBox.Text.Trim())) ?? "C:\\";
                var drive = new DriveInfo(root);
                if (drive.IsReady)
                {
                    double freeGb = drive.AvailableFreeSpace / (1024.0 * 1024.0 * 1024.0);
                    freeText = $"  |  Available: {freeGb:0.0} GB";
                }
            }
            catch { }
            RequiredSpaceText.Text = $"Required space: {reqMb:0} MB{freeText}";
        }

        private void Log(string msg)
        {
            _logBuilder.AppendLine($"[{DateTime.Now:yyyy-MM-dd HH:mm:ss}] {msg}");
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
            _currentView = target;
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

        private void Window_KeyDown(object sender, System.Windows.Input.KeyEventArgs e)
        {
            if (e.Key == Key.Escape)
            {
                if (_currentView == ViewAdvanced || _currentView == ViewTerms) ShowView(ViewWelcome);
                else if (_currentView == ViewInstalling) CancelInstall_Click(sender, e);
                else Close();
            }
            else if (e.Key == Key.Enter)
            {
                if (_currentView == ViewWelcome) StartInstall_Click(sender, e);
                else if (_currentView == ViewFinished) LaunchApp_Click(sender, e);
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
                Description = "Select BuildBox installation folder",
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
            var muted = new SolidColorBrush((System.Windows.Media.Color)ColorConverter.ConvertFromString("#27272A"));

            Dot0.Width = idx == 0 ? 24 : 8; Dot0.Background = idx == 0 ? grad : muted;
            Dot1.Width = idx == 1 ? 24 : 8; Dot1.Background = idx == 1 ? grad : muted;
            Dot2.Width = idx == 2 ? 24 : 8; Dot2.Background = idx == 2 ? grad : muted;
        }

        public void ExecuteSilentInstall()
        {
            string targetDir = InstallPathBox.Text.Trim();
            RunInstallation(targetDir, addDesktop: true, addStartMenu: true, addStartup: false, CancellationToken.None);
            if (_autoLaunch)
            {
                string appExe = Path.Combine(targetDir, "BuildBox.exe");
                if (File.Exists(appExe))
                {
                    Process.Start(new ProcessStartInfo(appExe) { UseShellExecute = true });
                }
            }
        }

        public void ExecuteSilentUninstall()
        {
            PerformUninstallCore(deleteData: false);
        }

        private async void StartInstall_Click(object sender, RoutedEventArgs e)
        {
            ShowView(ViewInstalling);
            SetProgress(0, "Preparing installation...");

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
                SetProgress(100, "Installation complete!");
                await Task.Delay(350);
                ShowView(ViewFinished);
            }
            catch (OperationCanceledException)
            {
                ShowView(ViewWelcome);
            }
            catch (Exception ex)
            {
                _lastErrorDetails = $"{ex}\n\n--- Install Log ---\n{_logBuilder}";
                ErrorMessageText.Text = ex.Message;
                ErrorCodeText.Text = $"Error Code: 0x{ex.HResult:X8}";
                ShowView(ViewError);
            }
        }

        private void CancelInstall_Click(object sender, RoutedEventArgs e)
        {
            var res = System.Windows.MessageBox.Show(
                "Cancel installation and revert any changes?",
                "Confirm Cancel",
                MessageBoxButton.YesNo,
                MessageBoxImage.Question,
                MessageBoxResult.No
            );
            if (res == MessageBoxResult.Yes)
            {
                _installCts?.Cancel();
            }
        }

        private void SetProgress(int pct, string status)
        {
            if (_silentMode) return;
            Dispatcher.Invoke(() =>
            {
                InstallPercentText.Text = $"{pct}%";
                InstallStatusText.Text = status;
                double maxW = Math.Max(600, ActualWidth - 64);
                InstallProgressFill.Width = maxW * (Math.Clamp(pct, 0, 100) / 100.0);
            });
        }

        private void ValidateTargetDirectory(string targetDir)
        {
            if (string.IsNullOrWhiteSpace(targetDir))
                throw new ArgumentException("Invalid installation path.");

            string fullPath = Path.GetFullPath(targetDir);
            string root = Path.GetPathRoot(fullPath) ?? "C:\\";
            var drive = new DriveInfo(root);
            if (!drive.IsReady)
                throw new IOException($"Drive {root} is not ready for writing.");

            long requiredWithBuffer = _requiredBytes + (25L * 1024 * 1024);
            if (drive.AvailableFreeSpace < requiredWithBuffer)
            {
                double needMb = requiredWithBuffer / (1024.0 * 1024.0);
                double availMb = drive.AvailableFreeSpace / (1024.0 * 1024.0);
                throw new IOException($"Insufficient disk space on {root}. Required: {needMb:0} MB, Available: {availMb:0} MB.");
            }

            Directory.CreateDirectory(fullPath);
            string probe = Path.Combine(fullPath, $".write_test_{Guid.NewGuid():N}.tmp");
            File.WriteAllText(probe, "ok");
            File.Delete(probe);
        }

        private void RunInstallation(string targetDir, bool addDesktop, bool addStartMenu, bool addStartup, CancellationToken ct)
        {
            _logBuilder.Clear();
            Log($"Starting installation v{_appVersion.TrimStart('v', 'V')} to '{targetDir}'");

            SetProgress(3, "Checking disk space and permissions...");
            ValidateTargetDirectory(targetDir);

            SetProgress(6, "Checking running processes...");
            foreach (var proc in Process.GetProcessesByName("BuildBox"))
            {
                try
                {
                    Log($"Closing running BuildBox process {proc.Id}");
                    proc.Kill();
                    proc.WaitForExit(4000);
                }
                catch { }
            }

            using var stream = GetPayloadStream()
                ?? throw new InvalidOperationException("Embedded application payload was not found.");

            using var archive = new ZipArchive(stream, ZipArchiveMode.Read);
            const int MaxEntryCount = 20000;
            const long MaxUncompressedBytes = 2L * 1024 * 1024 * 1024;
            if (archive.Entries.Count > MaxEntryCount)
                throw new InvalidDataException($"Payload exceeds max entry limit ({MaxEntryCount}).");

            string canonicalTarget = Path.GetFullPath(targetDir).TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar);
            var targetInfo = new DirectoryInfo(canonicalTarget);
            if (targetInfo.Exists && (targetInfo.Attributes & FileAttributes.ReparsePoint) != 0)
                throw new IOException("Target installation directory cannot be a symlink or junction.");

            string parentDir = Path.GetDirectoryName(canonicalTarget) ?? canonicalTarget;
            string runGuid = Guid.NewGuid().ToString("N");
            string stagingDir = Path.Combine(parentDir, $".BuildBox.staging.{runGuid}");
            string backupDir = Path.Combine(parentDir, $".BuildBox.backup.{runGuid}");
            string stagingPrefix = Path.GetFullPath(stagingDir).TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar) + Path.DirectorySeparatorChar;

            int total = Math.Max(1, archive.Entries.Count);
            int done = 0;
            long extractedBytes = 0;
            var createdFiles = new List<string>();
            bool isFreshDir = !Directory.Exists(canonicalTarget) ||
                (Directory.GetFiles(canonicalTarget).Length == 0 && Directory.GetDirectories(canonicalTarget).Length == 0);
            bool swappedToTarget = false;

            try
            {
                Directory.CreateDirectory(stagingDir);
                SetProgress(10, $"Extracting files (0 / {total})...");
                foreach (var entry in archive.Entries)
                {
                    ct.ThrowIfCancellationRequested();
                    string rawRel = entry.FullName.Replace('/', Path.DirectorySeparatorChar).TrimStart(Path.DirectorySeparatorChar);
                    if (string.IsNullOrWhiteSpace(rawRel)) continue;

                    string destPath = Path.GetFullPath(Path.Combine(stagingDir, rawRel));
                    if (!destPath.StartsWith(stagingPrefix, StringComparison.OrdinalIgnoreCase))
                        throw new InvalidDataException($"Blocked unsafe archive entry path: {entry.FullName}");

                    if (string.IsNullOrEmpty(entry.Name))
                    {
                        Directory.CreateDirectory(destPath);
                    }
                    else
                    {
                        extractedBytes += Math.Max(0, entry.Length);
                        if (extractedBytes > MaxUncompressedBytes)
                            throw new InvalidDataException("Payload exceeds maximum allowed uncompressed size (2 GB).");
                        Directory.CreateDirectory(Path.GetDirectoryName(destPath)!);
                        using var entryStream = entry.Open();
                        using var outFs = new FileStream(destPath, FileMode.Create, FileAccess.Write, FileShare.None);
                        byte[] buf = new byte[81920];
                        int read;
                        long entryWritten = 0;
                        while ((read = entryStream.Read(buf, 0, buf.Length)) > 0)
                        {
                            ct.ThrowIfCancellationRequested();
                            entryWritten += read;
                            if (entryWritten > 512L * 1024 * 1024)
                                throw new InvalidDataException($"Archive entry exceeds per-file limit: {entry.FullName}");
                            outFs.Write(buf, 0, read);
                        }
                    }

                    done++;
                    if (done % 5 == 0 || done == total)
                    {
                        int pct = 10 + (int)(done * 70.0 / total);
                        SetProgress(pct, $"Extracting files ({done} / {total})...");
                    }
                }

                string stagedAppExe = Path.Combine(stagingDir, "BuildBox.exe");
                if (!File.Exists(stagedAppExe))
                    throw new FileNotFoundException("Could not verify BuildBox.exe after extraction.", stagedAppExe);

                SetProgress(84, "Installing uninstaller...");
                string selfExe = Process.GetCurrentProcess().MainModule?.FileName ?? Environment.ProcessPath ?? "";
                string stagedUninstallExe = Path.Combine(stagingDir, "Uninstall.exe");
                if (!string.IsNullOrEmpty(selfExe) && File.Exists(selfExe) &&
                    !string.Equals(Path.GetFullPath(selfExe), Path.GetFullPath(stagedUninstallExe), StringComparison.OrdinalIgnoreCase))
                {
                    File.Copy(selfExe, stagedUninstallExe, overwrite: true);
                }

                SetProgress(88, "Applying staged installation...");
                if (!isFreshDir && Directory.Exists(canonicalTarget))
                {
                    Directory.Move(canonicalTarget, backupDir);
                }
                else if (Directory.Exists(canonicalTarget))
                {
                    Directory.Delete(canonicalTarget, recursive: false);
                }
                Directory.Move(stagingDir, canonicalTarget);
                swappedToTarget = true;

                string appExe = Path.Combine(canonicalTarget, "BuildBox.exe");
                string uninstallExe = Path.Combine(canonicalTarget, "Uninstall.exe");
                createdFiles.Add(appExe);

                SetProgress(92, "Creating shortcuts...");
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
                    CreateShortcut(Path.Combine(smDir, "Uninstall BuildBox Desktop.lnk"), uninstallExe, "Uninstall BuildBox Desktop", "--uninstall");
                }

                using (var runKey = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Run", writable: true))
                {
                    if (addStartup) runKey?.SetValue("BuildBoxDesktop", $"\"{appExe}\"");
                    else runKey?.DeleteValue("BuildBoxDesktop", throwOnMissingValue: false);
                }

                SetProgress(97, "Registering application with Windows...");
                int estimatedKb = (int)Math.Max(1024, _requiredBytes / 1024);
                using (var uninstKey = Registry.CurrentUser.CreateSubKey(@"Software\Microsoft\Windows\CurrentVersion\Uninstall\BuildBoxDesktop"))
                {
                    uninstKey.SetValue("DisplayName", "BuildBox Desktop");
                    uninstKey.SetValue("DisplayVersion", _appVersion.TrimStart('v'));
                    uninstKey.SetValue("Publisher", "BuildBox");
                    uninstKey.SetValue("URLInfoAbout", "https://github.com/mohmaedeslam00116/BuildBox-Desktop");
                    uninstKey.SetValue("DisplayIcon", appExe);
                    uninstKey.SetValue("InstallLocation", targetDir);
                    uninstKey.SetValue("InstallDate", DateTime.Now.ToString("yyyyMMdd"));
                    uninstKey.SetValue("EstimatedSize", estimatedKb, RegistryValueKind.DWord);
                    uninstKey.SetValue("UninstallString", $"\"{uninstallExe}\" --uninstall");
                    uninstKey.SetValue("QuietUninstallString", $"\"{uninstallExe}\" --uninstall --silent");
                    uninstKey.SetValue("NoModify", 1, RegistryValueKind.DWord);
                    uninstKey.SetValue("NoRepair", 1, RegistryValueKind.DWord);
                }

                Log("Installation completed successfully.");
                try { File.WriteAllText(Path.Combine(targetDir, "install.log"), _logBuilder.ToString(), Encoding.UTF8); } catch { }
            }
                try { if (Directory.Exists(backupDir)) Directory.Delete(backupDir, recursive: true); } catch { }
            }
            catch (Exception ex)
            {
                Log($"Installation aborted/failed: {ex.Message}. Rolling back...");
                try { if (Directory.Exists(stagingDir)) Directory.Delete(stagingDir, recursive: true); } catch { }
                if (swappedToTarget)
                {
                    try { if (Directory.Exists(canonicalTarget)) Directory.Delete(canonicalTarget, recursive: true); } catch { }
                    if (!isFreshDir && Directory.Exists(backupDir))
                    {
                        try { Directory.Move(backupDir, canonicalTarget); } catch { }
                    }
                }
                throw;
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
                    string args = ShowReleaseNotesBox.IsChecked == true ? "--release-notes" : "";
                    Process.Start(new ProcessStartInfo(appExe, args) { UseShellExecute = true });
                }
            }
            catch { }
            Close();
        }

        private void OpenInstallDir_Click(object sender, RoutedEventArgs e)
        {
            try
            {
                string dir = InstallPathBox.Text.Trim();
                if (Directory.Exists(dir))
                {
                    Process.Start(new ProcessStartInfo("explorer.exe", $"\"{dir}\"") { UseShellExecute = true });
                }
            }
            catch { }
        }

        private void CopyError_Click(object sender, RoutedEventArgs e)
        {
            try
            {
                System.Windows.Clipboard.SetText(string.IsNullOrEmpty(_lastErrorDetails) ? ErrorMessageText.Text : _lastErrorDetails);
                CopyErrorLabel.Text = "Copied ✓";
            }
            catch { }
        }

        private void PerformUninstall_Click(object sender, RoutedEventArgs e)
        {
            PerformUninstallCore(DeleteAppDataBox.IsChecked == true);
            UninstallConfirmPanel.Visibility = Visibility.Collapsed;
            UninstallDonePanel.Visibility = Visibility.Visible;
        }

        private void PerformUninstallCore(bool deleteData)
        {
            try
            {
                foreach (var proc in Process.GetProcessesByName("BuildBox"))
                {
                    try { proc.Kill(); proc.WaitForExit(3000); } catch { }
                }

                var (installDir, _) = GetExistingInstallInfo();
                if (string.IsNullOrEmpty(installDir))
                {
                    installDir = Path.GetDirectoryName(Process.GetCurrentProcess().MainModule?.FileName ?? "");
                }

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
                    Process.Start(new ProcessStartInfo("cmd.exe", $"/c timeout /t 2 /nobreak >nul & rmdir /s /q \"{installDir}\"")
                    {
                        CreateNoWindow = true,
                        UseShellExecute = false
                    });
                }
            }
            catch { }
        }
    }
}
