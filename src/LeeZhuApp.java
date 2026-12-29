import javax.swing.SwingUtilities;

public class LeeZhuApp {
    public static void main(String[] args) {
        //running the proj
        SwingUtilities.invokeLater(() -> new LeeZhuPasswordApp(new LeeZhuPasswordPannel()));
    }
}
