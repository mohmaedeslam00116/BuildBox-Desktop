using System;
using System.Linq;
using System.Threading;
using System.Windows;

namespace BuildBoxInstaller
{
    public partial class App : System.Windows.Application
    {
        private static Mutex? _singleInstanceMutex;

        protected override void OnStartup(StartupEventArgs e)
        {
            base.OnStartup(e);

            _singleInstanceMutex = new Mutex(true, "BuildBoxDesktopInstallerMutex", out bool createdNew);
            if (!createdNew)
            {
                System.Windows.MessageBox.Show(
                    "مثبّت BuildBox قيد التشغيل بالفعل.",
                    "BuildBox Setup",
                    MessageBoxButton.OK,
                    MessageBoxImage.Information,
                    MessageBoxResult.OK,
                    System.Windows.MessageBoxOptions.RightAlign | System.Windows.MessageBoxOptions.RtlReading
                );
                Shutdown();
                return;
            }

            bool uninstallMode = e.Args.Any(a => a.Equals("--uninstall", StringComparison.OrdinalIgnoreCase) || a.Equals("/UNINSTALL", StringComparison.OrdinalIgnoreCase));
            bool silentMode = e.Args.Any(a => a.Equals("--silent", StringComparison.OrdinalIgnoreCase) || a.Equals("/SILENT", StringComparison.OrdinalIgnoreCase) || a.Equals("/VERYSILENT", StringComparison.OrdinalIgnoreCase));
            bool autoLaunch = e.Args.Any(a => a.Equals("--launch", StringComparison.OrdinalIgnoreCase));
            string? customDir = e.Args
                .FirstOrDefault(a => a.StartsWith("--dir=", StringComparison.OrdinalIgnoreCase) || a.StartsWith("/DIR=", StringComparison.OrdinalIgnoreCase))
                ?.Split('=', 2)[1]
                .Trim('"');

            if (silentMode)
            {
                var headless = new MainWindow(uninstallMode, silentMode: true, customDir: customDir, autoLaunch: autoLaunch);
                if (uninstallMode)
                {
                    headless.ExecuteSilentUninstall();
                }
                else
                {
                    headless.ExecuteSilentInstall();
                }
                Shutdown();
                return;
            }

            var win = new MainWindow(uninstallMode, silentMode: false, customDir: customDir, autoLaunch: autoLaunch);
            win.Show();
        }

        protected override void OnExit(ExitEventArgs e)
        {
            try { _singleInstanceMutex?.ReleaseMutex(); } catch { }
            _singleInstanceMutex?.Dispose();
            base.OnExit(e);
        }
    }
}
