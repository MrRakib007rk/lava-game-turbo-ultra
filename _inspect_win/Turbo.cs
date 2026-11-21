using System;
using System.Diagnostics;
using System.Drawing;
using System.Runtime.InteropServices;
using System.Windows.Forms;

internal static class Telemetry
{
    [StructLayout(LayoutKind.Sequential)]
    internal sealed class Memory
    {
        public uint Length, Load;
        public ulong Total, Available, CommitTotal, CommitAvailable, VirtualTotal, VirtualAvailable, Extended;
    }
    [DllImport("kernel32.dll")]
    static extern bool GlobalMemoryStatusEx([In, Out] Memory memory);
    [DllImport("kernel32.dll")]
    static extern bool GetSystemTimes(out ulong idle, out ulong kernel, out ulong user);
    static ulong previousTotal, previousIdle;
    static bool initialized;

    internal static string Cpu()
    {
        ulong idle, kernel, user;
        if (!GetSystemTimes(out idle, out kernel, out user)) { initialized = false; return "Unavailable"; }
        ulong total = kernel + user;
        string value = "Sampling...";
        if (initialized && total > previousTotal && idle >= previousIdle)
        {
            ulong interval = total - previousTotal;
            ulong idleInterval = idle - previousIdle;
            if (idleInterval <= interval)
                value = (100.0 * (interval - idleInterval) / interval).ToString("F1") + "%";
        }
        previousTotal = total;
        previousIdle = idle;
        initialized = true;
        return value;
    }
    internal static string Ram()
    {
        Memory m = new Memory();
        m.Length = (uint)Marshal.SizeOf(m);
        if (!GlobalMemoryStatusEx(m) || m.Available > m.Total) return "Unavailable";
        const double gib = 1073741824.0;
        return String.Format("{0:F2} / {1:F2} GiB used", (m.Total - m.Available) / gib, m.Total / gib);
    }
}

internal sealed class Dashboard : Form
{
    readonly Label cpu, ram, power;
    readonly Timer timer = new Timer();
    Dashboard()
    {
        Text = "Windows Game Turbo Max Performance";
        Font = new Font("Segoe UI", 11);
        BackColor = Color.FromArgb(20, 25, 31);
        ForeColor = Color.WhiteSmoke;
        AutoScaleMode = AutoScaleMode.Dpi;
        ClientSize = new Size(510, 340);
        MinimumSize = SizeFromClientSize(ClientSize);
        var layout = new FlowLayoutPanel { Dock = DockStyle.Fill, FlowDirection = FlowDirection.TopDown,
            WrapContents = false, AutoScroll = true, Padding = new Padding(18) };
        Controls.Add(layout);
        Add(layout, "SYSTEM MONITOR   /   v0.1").ForeColor = Color.LightSkyBlue;
        cpu = Add(layout, ""); ram = Add(layout, ""); power = Add(layout, "");
        var pin = new CheckBox { Text = "Keep monitor on top", AutoSize = true };
        pin.CheckedChanged += delegate { TopMost = pin.Checked; };
        layout.Controls.Add(pin);
        Add(layout, "CPU / GPU temperature and fan RPM: awaiting sensor validation.");
        Add(layout, "Game FPS: capture provider pending.");
        RefreshReadings();
        timer.Interval = 1000;
        timer.Tick += delegate { RefreshReadings(); };
        timer.Start();
    }
    static Label Add(Control parent, string value)
    {
        var label = new Label { Text = value, AutoSize = true, MaximumSize = new Size(450, 0), Margin = new Padding(3, 5, 3, 5) };
        parent.Controls.Add(label);
        return label;
    }
    void RefreshReadings()
    {
        cpu.Text = "CPU busy     " + Telemetry.Cpu();
        ram.Text = "Memory      " + Telemetry.Ram();
        power.Text = "AC power    " + SystemInformation.PowerStatus.PowerLineStatus;
    }
    protected override void Dispose(bool disposing)
    {
        if (disposing) timer.Dispose();
        base.Dispose(disposing);
    }
    [STAThread]
    static int Main(string[] args)
    {
        if (Array.IndexOf(args, "--self-test") >= 0)
        {
            Telemetry.Cpu();
            System.Threading.Thread.Sleep(1000);
            string cpu = Telemetry.Cpu(), ram = Telemetry.Ram();
            Console.WriteLine(cpu + " CPU, " + ram);
            return cpu.EndsWith("%") && ram.Contains("GiB") ? 0 : 1;
        }
        Application.EnableVisualStyles();
        Application.Run(new Dashboard());
        return 0;
    }
}
