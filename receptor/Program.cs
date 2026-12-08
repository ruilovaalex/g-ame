// Receptor de Control Móvil: ventana, icono junto al reloj y servidor para los celulares.
static class Program
{
    [STAThread]
    static void Main(string[] args)
    {
        ApplicationConfiguration.Initialize();

        // Para revisar el diseño: dibuja la ventana en una imagen y sale.
        int shot = Array.IndexOf(args, "--captura");
        if (shot >= 0)
        {
            MainForm.Preview(args[shot + 1]);
            return;
        }

        using var once = new Mutex(true, "ControlMovilReceptor", out bool first);
        if (!first)
        {
            MessageBox.Show("El receptor ya está abierto. Búscalo junto al reloj.", "Control Móvil");
            return;
        }

        using var server = new Server(args.Contains("--local"));
        if (server.Error != null)
        {
            MessageBox.Show(server.Error, "Control Móvil");
            return;
        }
        server.Start();
        Application.Run(new MainForm(server));
    }
}
