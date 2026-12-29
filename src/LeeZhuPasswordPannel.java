/**
 * @author Jackson Lee
 */

import javax.swing.*;
import javax.swing.event.*;
import java.awt.*;
import java.awt.Font;

public class LeeZhuPasswordPannel extends JPanel {
    private final int SCREEN_WIDTH = 400;
    private final int SCREEN_HEIGHT = 400;
    private final int MSG_BOX_WIDTH = 200;
    private final int MSG_BOX_HEIGHT = 50;
    private JTextField messageField = new JTextField(25);
    private JButton generateButton = new JButton("Generate Password");
    private String password;
    private Color passwordStrengthColor;
    private int colorLength;
    private int passwordStrength;
    private JLabel strengthExplanation;
    private LeeZhuPasswords passwordTester;

    LeeZhuPasswordPannel() {
        this.setLayout(null);
        this.setPreferredSize(new Dimension(SCREEN_WIDTH, SCREEN_HEIGHT));
        password = "";
        start();
        passwordStrengthColor = Color.RED;
        colorLength = (SCREEN_WIDTH - 60) / 4;
        passwordStrength = 0;
    }


    public void paintComponent(Graphics g){
        super.paintComponent(g);
        draw(g);
    }
    public void draw(Graphics g){
        g.setColor(passwordStrengthColor);
        g.fillRect(30, 250, colorLength, 20);
        g.setColor(Color.BLACK);
        g.drawRect(30, 250, SCREEN_WIDTH - 60, 20);
        g.drawLine((SCREEN_WIDTH - 60) / 4 + 30, 250, (SCREEN_WIDTH - 60) / 4 + 30, 270);
        g.drawLine((SCREEN_WIDTH - 60) / 4 * 2 + 30, 250, (SCREEN_WIDTH - 60) / 4 * 2 + 30, 270);
        g.drawLine((SCREEN_WIDTH - 60) / 4 * 3 + 30, 250, (SCREEN_WIDTH - 60) / 4 * 3 + 30, 270);
    }
    public void start() {
        passwordTester = new LeeZhuPasswords();
        msg_Box();
        generate_Button();
        passwordStrengthExplanation();
    }

    public void msg_Box() {
        messageField.setBounds(SCREEN_WIDTH / 2 - MSG_BOX_WIDTH / 2, 50, MSG_BOX_WIDTH, MSG_BOX_HEIGHT);
        messageField.setVisible(true);
        messageField.setFont(new Font("Arial", Font.BOLD, 16));
        messageField.setFocusable(true);
        messageField.setMargin(new Insets(5,10,5,10));
        this.add(messageField);
        // Runs on every change: typing, pasting and the generate button
        messageField.getDocument().addDocumentListener(new DocumentListener() {
                public void insertUpdate(DocumentEvent e) { passwordChanged(); }
                public void removeUpdate(DocumentEvent e) { passwordChanged(); }
                public void changedUpdate(DocumentEvent e) { passwordChanged(); }
            });
    }

    public void generate_Button() {
        generateButton.setBounds(SCREEN_WIDTH / 2 - MSG_BOX_WIDTH / 2, 115, MSG_BOX_WIDTH, 30);
        this.add(generateButton);
        generateButton.addActionListener(e -> {
            messageField.setText(LeeZhuPasswords.generatePassword());
            // Selected so it is ready to copy
            messageField.requestFocusInWindow();
            messageField.selectAll();
        });
    }

    private void passwordChanged() {
        password = messageField.getText();
        testPassword();
        repaint();
    }

    public void testPassword() {
        passwordTester.setPassword(password);
        try {
            passwordStrength = passwordTester.determineStrength();
            if (passwordStrength == 4) {
                showStrength("Strong", Color.GREEN, 4);
            } else if (passwordStrength == 3) {
                showStrength("Good", Color.YELLOW, 3);
            } else if (passwordStrength == 2) {
                showStrength("Fair", Color.ORANGE, 2);
            } else {
                showStrength(passwordStrength == 1 ? "Weak" : "Very weak", Color.RED, 1);
            }
        } catch (LeeZhuPasswordFormatException e) {
            passwordStrength = 0;
            showStrength(password.isEmpty() ? "" : e.getMessage(), Color.RED, 1);
        }
    }

    private void showStrength(String text, Color color, int sections) {
        strengthExplanation.setText(text);
        passwordStrengthColor = color;
        colorLength = (SCREEN_WIDTH - 60) / 4 * sections;
    }

    public void passwordStrengthExplanation() {
        strengthExplanation = new JLabel("", SwingConstants.CENTER);
        strengthExplanation.setFont(new Font("Calibri", Font.BOLD, 38));
        strengthExplanation.setBounds(0, SCREEN_HEIGHT / 2 - 5, SCREEN_WIDTH, 50);
        this.add(strengthExplanation);
    }
}
