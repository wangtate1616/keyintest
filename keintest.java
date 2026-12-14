import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public class keintest {
    private static final String CHINESE_CHARACTERS =
            "的一是在不了有和人這中大為上個國我以要他時來用們生到作地於出就分對成會可主發年動同工也能下過子說產種面而方後多定行學法所民得經十三之進著等部度家電力裡如水化高自二理起小物現實加量都兩體制機當使點從業本去把性好應開它合還因由其些然前外天政四日那社義事平形相全表間樣與關各重新線內數正心反你明看原又麼利比或但質氣第向道命此變條只沒結解問意建月公無系軍很情者最立代想已通並提直題";
    private static final String GENERAL_CHARACTERS =
            CHINESE_CHARACTERS.substring(0, 90);
    private static final String MEDIUM_CHARACTERS =
            CHINESE_CHARACTERS.substring(90);
    private static final String HARD_CHARACTERS =
            "巍巖嶇嶄嶼巒彝彿徵忿悖悸愆愣愴愾懊懈懋懵戕戛戟扈拚挈挹捋捩"
            + "掄掙掠掰搥搾摟撚撩撫攫攣攤攩敕敝敘斕斛斟旖曩曬朧朮朴杈"
            + "柁柞栘桀桴梏棧楔楞楷榔榫樛橈檄檐檜檬檳櫛櫝櫟櫨櫺歟殞殤"
            + "氅氍汜汲沅泅泓洄洹浹涅淞渙渺湫滂滕滬漪潑澹濂濛瀘瀟瀲"
            + "灌灞焙煒熾燄牖犒犛狳猗猥獰玳珩琿瑁瑣璣璨瓏甌甓畚疇疝"
            + "疣疥疱疳痍痔痣瘀瘁瘦瘴癘癭皚皰皴皺盎盞瞽瞿矜矯矲砭砝硃"
            + "硌硯碣磋磬磲礪祀祓禎禿秕秫稔稷穡穹窠窈窕窺竅竇竽筍箋"
            + "箏箸篆篁篛簞簣簫簷簸簽簾籟籥糗糜糝糲紈紉紜絳綃綬綰緹"
            + "縈縞縲繫繭纘纛纜缶罔罕罌羈羌羋羣翕翡翥翮耄耋耒耘耨聒"
            + "聶肅肄肱肴胛胥胤胭脣脩腆腓腴膂膈膊膾臏臘舂舫舳艮艨艫";

    private static final int WINDOW_WIDTH = 1120;
    private static final int WINDOW_HEIGHT = 720;
    private static final int PLAY_WIDTH = 860;
    private static final int SIDE_PANEL_WIDTH = 260;
    private static final int BOTTOM_MARGIN = 58;
    private static final int FALL_SPEED = 2;
    private static final int INITIAL_SPAWN_INTERVAL_MS = 700;
    private static final int MIN_SPAWN_INTERVAL_MS = 180;
    private static final int INITIAL_MAX_CHARACTERS = 18;
    private static final int MAX_CHARACTERS = 42;
    private static final long DIFFICULTY_RAMP_MS = 120000;
    private static final int SESSION_LIMIT_MS = 600000;

    private final Random random = new Random();
    private final List<FallingCharacter> fallingCharacters = new ArrayList<>();
    private final List<Character> recentCharacters = new ArrayList<>();
    private final Font chineseFont = new Font("Microsoft JhengHei", Font.BOLD, 26);
    private final Font statusFont = new Font("Microsoft JhengHei", Font.PLAIN, 18);
    private final Font titleFont = new Font("Microsoft JhengHei", Font.BOLD, 24);
    private final Font averageFont = new Font("Microsoft JhengHei", Font.BOLD, 36);
    private long startTimeMillis;
    private int score;
    private int missed;
    private String message = "請輸入畫面上的中文字";

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new keintest().createAndShowGui());
    }

    private void createAndShowGui() {
        JFrame frame = new JFrame("中文打字練習");
        GamePanel gamePanel = new GamePanel();
        gamePanel.setEndAction(() -> System.exit(0));

        frame.setIconImage(createAppIcon());
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setResizable(false);
        frame.add(gamePanel);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        gamePanel.requestFocusInWindow();
        startTimeMillis = System.currentTimeMillis();

        Timer fallTimer = new Timer(16, event -> {
            gamePanel.moveCharacters();
            gamePanel.repaint();
        });
        Timer spawnTimer = new Timer(INITIAL_SPAWN_INTERVAL_MS, event -> {
            gamePanel.spawnCharacter();
            ((Timer) event.getSource()).setDelay(gamePanel.getSpawnInterval());
            gamePanel.repaint();
        });
        Timer sessionTimer = new Timer(SESSION_LIMIT_MS, event -> System.exit(0));
        sessionTimer.setRepeats(false);

        fallTimer.start();
        spawnTimer.start();
        sessionTimer.start();
        for (int i = 0; i < 6; i++) {
            gamePanel.spawnCharacter();
        }
    }

    private final class GamePanel extends JPanel {
        private final JButton endButton = new JButton("結束");
        private final JLabel difficultyLabel = new JLabel("文字難度");
        private final JComboBox<String> difficultyComboBox =
                new JComboBox<>(new String[]{"一般", "中等", "困難"});
        private Runnable endAction = () -> {};

        private GamePanel() {
            setLayout(null);
            setPreferredSize(new Dimension(WINDOW_WIDTH, WINDOW_HEIGHT));
            setBackground(new Color(248, 250, 252));
            setFocusable(true);

            endButton.setBounds(PLAY_WIDTH + 45, WINDOW_HEIGHT - 90, 170, 44);
            endButton.setFont(statusFont);
            endButton.setFocusable(false);
            endButton.addActionListener(event -> endAction.run());
            add(endButton);

            difficultyLabel.setBounds(PLAY_WIDTH + 45, 205, 170, 28);
            difficultyLabel.setFont(statusFont);
            add(difficultyLabel);

            difficultyComboBox.setBounds(PLAY_WIDTH + 45, 238, 170, 36);
            difficultyComboBox.setFont(statusFont);
            difficultyComboBox.setFocusable(false);
            add(difficultyComboBox);

            addKeyListener(new KeyAdapter() {
                @Override
                public void keyTyped(KeyEvent event) {
                    char typed = event.getKeyChar();
                    if (Character.isISOControl(typed)) {
                        return;
                    }

                    boolean removed = false;
                    for (int i = fallingCharacters.size() - 1; i >= 0; i--) {
                        FallingCharacter character = fallingCharacters.get(i);
                        if (character.value == typed) {
                            fallingCharacters.remove(i);
                            score++;
                            message = "答對了：" + typed;
                            removed = true;
                            break;
                        }
                    }

                    if (!removed) {
                        missed++;
                        message = "沒有這個字：" + typed;
                    }
                    repaint();
                }
            });
        }

        private void setEndAction(Runnable action) {
            endAction = action;
        }

        private void spawnCharacter() {
            if (fallingCharacters.size() >= getMaxCharacters()) {
                return;
            }

            char value = getRandomCharacter(getCharacterPool());
            FontMetrics metrics = getFontMetrics(chineseFont);
            int boxWidth = metrics.charWidth(value) + 18;
            int boxHeight = metrics.getHeight() + 12;
            int x = random.nextInt(Math.max(1, PLAY_WIDTH - boxWidth - 20)) + 10;
            int y = -boxHeight;

            for (FallingCharacter existing : fallingCharacters) {
                if (horizontalOverlap(x, boxWidth, existing)) {
                    y = Math.min(y, existing.y - boxHeight);
                }
            }

            fallingCharacters.add(
                    new FallingCharacter(value, x, y, boxWidth, boxHeight));
        }

        private String getCharacterPool() {
            Object selected = difficultyComboBox.getSelectedItem();
            if ("中等".equals(selected)) {
                return MEDIUM_CHARACTERS;
            }
            if ("困難".equals(selected)) {
                return HARD_CHARACTERS;
            }
            return GENERAL_CHARACTERS;
        }

        private char getRandomCharacter(String pool) {
            List<Character> availableCharacters = new ArrayList<>();
            for (char candidate : pool.toCharArray()) {
                if (!isFalling(candidate) && !recentCharacters.contains(candidate)) {
                    availableCharacters.add(candidate);
                }
            }

            if (availableCharacters.isEmpty()) {
                for (char candidate : pool.toCharArray()) {
                    if (!isFalling(candidate)) {
                        availableCharacters.add(candidate);
                    }
                }
            }

            char value;
            if (availableCharacters.isEmpty()) {
                value = pool.charAt(random.nextInt(pool.length()));
            } else {
                value = availableCharacters.get(
                        random.nextInt(availableCharacters.size()));
            }

            recentCharacters.add(value);
            if (recentCharacters.size() > 20) {
                recentCharacters.remove(0);
            }
            return value;
        }

        private boolean isFalling(char value) {
            for (FallingCharacter character : fallingCharacters) {
                if (character.value == value) {
                    return true;
                }
            }
            return false;
        }

        private int getSpawnInterval() {
            long elapsed = System.currentTimeMillis() - startTimeMillis;
            double progress = Math.min(1.0, elapsed / (double) DIFFICULTY_RAMP_MS);
            return INITIAL_SPAWN_INTERVAL_MS
                    - (int) ((INITIAL_SPAWN_INTERVAL_MS - MIN_SPAWN_INTERVAL_MS)
                    * progress);
        }

        private int getMaxCharacters() {
            long elapsed = System.currentTimeMillis() - startTimeMillis;
            double progress = Math.min(1.0, elapsed / (double) DIFFICULTY_RAMP_MS);
            return INITIAL_MAX_CHARACTERS
                    + (int) ((MAX_CHARACTERS - INITIAL_MAX_CHARACTERS) * progress);
        }

        private void moveCharacters() {
            int floorY = WINDOW_HEIGHT - BOTTOM_MARGIN;
            for (FallingCharacter character : fallingCharacters) {
                int targetY = floorY - character.height;
                for (FallingCharacter other : fallingCharacters) {
                    if (other == character || !horizontalOverlap(character, other)) {
                        continue;
                    }

                    int characterBottom = character.y + character.height;
                    if (other.y >= characterBottom) {
                        targetY = Math.min(targetY, other.y - character.height);
                    }
                }

                character.y = Math.min(character.y + FALL_SPEED, targetY);
            }
        }

        private boolean horizontalOverlap(FallingCharacter first,
                                          FallingCharacter second) {
            return first.x < second.x + second.width
                    && second.x < first.x + first.width;
        }

        private boolean horizontalOverlap(int x, int width,
                                          FallingCharacter other) {
            return x < other.x + other.width
                    && other.x < x + width;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int floorY = WINDOW_HEIGHT - BOTTOM_MARGIN;
            g2.setColor(new Color(233, 238, 244));
            g2.fillRect(PLAY_WIDTH, 0, SIDE_PANEL_WIDTH, WINDOW_HEIGHT);
            g2.setColor(new Color(180, 190, 202));
            g2.drawLine(PLAY_WIDTH, 0, PLAY_WIDTH, WINDOW_HEIGHT);

            g2.setColor(new Color(210, 218, 228));
            g2.drawLine(0, floorY, PLAY_WIDTH, floorY);

            g2.setColor(new Color(90, 100, 115));
            g2.setFont(statusFont);
            g2.drawString("正確：" + score, 18, WINDOW_HEIGHT - 28);
            g2.drawString("錯誤：" + missed, 160, WINDOW_HEIGHT - 28);
            g2.drawString(message, 18, WINDOW_HEIGHT - 8);

            g2.setColor(new Color(30, 40, 55));
            g2.setFont(titleFont);
            g2.drawString("打字速度", PLAY_WIDTH + 48, 78);
            g2.setFont(averageFont);
            g2.setColor(new Color(40, 92, 170));
            g2.drawString(String.format("%.1f", averageCharactersPerMinute()),
                    PLAY_WIDTH + 62, 135);
            g2.setFont(statusFont);
            g2.setColor(new Color(90, 100, 115));
            g2.drawString("平均每分鐘字數", PLAY_WIDTH + 43, 168);

            g2.setFont(chineseFont);
            FontMetrics metrics = g2.getFontMetrics();
            for (FallingCharacter character : fallingCharacters) {
                g2.setColor(Color.WHITE);
                g2.fillRect(character.x, character.y,
                        character.width, character.height);
                g2.setColor(new Color(40, 92, 170));
                g2.drawRect(character.x, character.y,
                        character.width - 1, character.height - 1);

                int textX = character.x
                        + (character.width - metrics.charWidth(character.value)) / 2;
                int textY = character.y
                        + (character.height - metrics.getHeight()) / 2
                        + metrics.getAscent();
                g2.setColor(new Color(30, 40, 55));
                g2.drawString(String.valueOf(character.value), textX, textY);
            }

            g2.dispose();
        }

        private double averageCharactersPerMinute() {
            long elapsedMillis = System.currentTimeMillis() - startTimeMillis;
            if (elapsedMillis <= 0) {
                return 0.0;
            }
            return score * 60000.0 / elapsedMillis;
        }
    }

    private BufferedImage createAppIcon() {
        BufferedImage icon = new BufferedImage(256, 256,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = icon.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setColor(new Color(40, 92, 170));
        graphics.fillRoundRect(8, 8, 240, 240, 48, 48);
        graphics.setColor(Color.WHITE);
        graphics.setFont(new Font("Microsoft JhengHei", Font.BOLD, 150));
        FontMetrics metrics = graphics.getFontMetrics();
        int textX = (256 - metrics.charWidth('字')) / 2;
        int textY = (256 - metrics.getHeight()) / 2 + metrics.getAscent();
        graphics.drawString("字", textX, textY);
        graphics.dispose();
        return icon;
    }

    private static final class FallingCharacter {
        private final char value;
        private final int width;
        private final int height;
        private int x;
        private int y;

        private FallingCharacter(char value, int x, int y, int width, int height) {
            this.value = value;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }
}
