using System;
using System.Linq;
using System.Windows;

namespace BuildBoxInstaller
{
    public partial class App : System.Windows.Application
    {
        protected override void OnStartup(StartupEventArgs e)
        {
            base.OnStartup(e);
            bool uninstallMode = e.Args.Any(a => a.Equals("--uninstall", StringComparison.OrdinalIgnoreCase));
            var win = new MainWindow(uninstallMode);
            win.Show();
        }
    }
}
