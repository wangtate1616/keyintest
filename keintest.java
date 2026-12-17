import java.awt.Color;
import java.awt.AlphaComposite;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.font.TextHitInfo;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputMethodEvent;
import java.awt.event.InputMethodListener;
import java.awt.im.InputMethodRequests;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.AttributedCharacterIterator;
import java.text.AttributedString;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.swing.JComboBox;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public class keintest {
    private static final int SOURCE_CHARACTER_COUNT = 4808;
    private static final int[] DIFFICULTY_CHARACTER_COUNTS = {
        1500, 2500, SOURCE_CHARACTER_COUNT
    };
    private static final String[] DIFFICULTY_OPTIONS = {
        "簡單", "普通", "困難"
    };
    private static final CharacterPool COMMON_CHARACTER_POOL =
            loadCommonCharacterPool();

    private static final double UI_SCALE = 0.9;
    private static final float TEXT_SCALE = 1.1f;
    private static final int WINDOW_HEIGHT = 900;
    private static final int PLAY_WIDTH = 964;
    private static final int SIDE_PANEL_WIDTH = 190;
    private static final int MENU_WIDTH = (SIDE_PANEL_WIDTH - 24) * 2 / 3;
    private static final int ACTION_BUTTON_WIDTH = 120;
    private static final int ACTION_BUTTON_HEIGHT = 40;
    private static final int ACTION_BUTTON_GAP = 8;
    private static final int WINDOW_WIDTH = PLAY_WIDTH + SIDE_PANEL_WIDTH;
    private static final int BOTTOM_MARGIN = 58;
    private static final int FALL_TIMER_INTERVAL_MS = 32;
    private static final double INITIAL_FALL_SPEED = 1.0;
    private static final double MAX_FALL_SPEED = 2.0;
    private static final int CHARACTER_CORNER_RADIUS = 12;
    private static final int SPAWN_INTERVAL_MS = 800;
    private static final int SPAWN_COUNT_PER_INTERVAL = 1;
    private static final int INITIAL_SPAWN_COUNT = 4;
    private static final int DEFAULT_SESSION_LIMIT_MS = 180000;
    private static final int[] SESSION_LIMIT_OPTIONS_MS = {
        60000, 180000, 300000, 600000
    };
    private static final String[] SESSION_LIMIT_OPTIONS = {
        "1 分鐘", "3 分鐘", "5 分鐘", "10 分鐘"
    };
    private static final int HORIZONTAL_BUCKET_WIDTH = 64;
    private static final int FLY_SPEED = 16;
    private static final int FLY_RISE_SPEED = 4;
    private static final int AUDIO_SAMPLE_RATE = 44100;
    private static final AudioFormat AUDIO_FORMAT = new AudioFormat(
            AUDIO_SAMPLE_RATE, 16, 1, true, false);
    private static volatile double soundVolume = 0.5;
    private static final ExecutorService SOUND_EXECUTOR =
            Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "keintest-sound");
                thread.setDaemon(true);
                return thread;
            });

    private final Random random = new Random();
    private final List<FallingCharacter> fallingCharacters = new ArrayList<>();
    private final List<FlyingCharacter> flyingCharacters = new ArrayList<>();
    private final Deque<Character> prioritizedCharactersForNextGame =
            new ArrayDeque<>();
    private final Font chineseFont = new Font(
            "Microsoft JhengHei", Font.BOLD, fontSize(26));
    private final Font statusFont = new Font(
            "Microsoft JhengHei", Font.PLAIN, fontSize(18));
    private final Font titleFont = new Font(
            "Microsoft JhengHei", Font.BOLD, fontSize(24));
    private final Font averageFont = new Font(
            "Microsoft JhengHei", Font.BOLD, fontSize(36));
    private long startTimeMillis;
    private long endTimeMillis;
    private int sessionLimitMillis = DEFAULT_SESSION_LIMIT_MS;
    private int score;
    private int missed;
    private int difficultyIndex = 0;
    private String message = "";
    private boolean gameStarted;
    private boolean gameFinished;
    private boolean gamePaused;
    private long pauseStartedAtMillis;
    private Timer fallTimer;
    private Timer spawnTimer;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new keintest().createAndShowGui());
    }

    private void createAndShowGui() {
        JFrame frame = new JFrame("中文打字練習");
        GamePanel gamePanel = new GamePanel();
        gamePanel.setEndAction(keintest::exitApplication);
        gamePanel.setStartAction(() -> startGame(gamePanel));
        gamePanel.setRestartAction(() -> restartGame(gamePanel));

        frame.setIconImage(createAppIcon());
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                exitApplication();
            }
        });
        frame.setResizable(false);
        frame.setAlwaysOnTop(true);
        frame.add(gamePanel);
        frame.pack();
        Dimension screenSize = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
        frame.setLocation((screenSize.width - frame.getWidth()) / 2, 0);
        frame.setVisible(true);
        gamePanel.requestFocusInWindow();

        fallTimer = new Timer(FALL_TIMER_INTERVAL_MS, event -> {
            if (remainingTimeMillis() <= 0) {
                finishGame(gamePanel);
                return;
            }
            gamePanel.moveCharacters();
            gamePanel.moveFlyingCharacters();
            gamePanel.repaint();
        });
        spawnTimer = new Timer(SPAWN_INTERVAL_MS, event -> {
            if (remainingTimeMillis() <= 0) {
                finishGame(gamePanel);
                return;
            }
            gamePanel.spawnCharacters(SPAWN_COUNT_PER_INTERVAL);
            gamePanel.repaint();
        });
    }

    private void startGame(GamePanel gamePanel) {
        if (gameStarted) {
            return;
        }

        gameStarted = true;
        gameFinished = false;
        gamePaused = false;
        startTimeMillis = System.currentTimeMillis();
        endTimeMillis = 0;
        gamePanel.setPauseButtonText("暫停");
        gamePanel.setPauseButtonEnabled(true);
        gamePanel.setDurationSelectionEnabled(false);
        gamePanel.setDifficultySelectionEnabled(false);
        gamePanel.spawnCharacters(INITIAL_SPAWN_COUNT);
        gamePanel.repaint();
        fallTimer.start();
        spawnTimer.start();
    }

    private void restartGame(GamePanel gamePanel) {
        if (gameStarted && !gameFinished) {
            prioritizedCharactersForNextGame.addAll(
                    gamePanel.getVisibleCharactersInReadingOrder());
        }
        fallTimer.stop();
        spawnTimer.stop();
        gameStarted = false;
        gameFinished = false;
        gamePaused = false;
        pauseStartedAtMillis = 0;
        startTimeMillis = 0;
        endTimeMillis = 0;
        gamePanel.setPauseButtonText("暫停");
        gamePanel.setPauseButtonEnabled(false);
        gamePanel.setDurationSelectionEnabled(true);
        gamePanel.setDifficultySelectionEnabled(true);
        gamePanel.resetGame();
        startGame(gamePanel);
    }

    private long remainingTimeMillis() {
        if (!gameStarted) {
            return sessionLimitMillis;
        }
        if (gameFinished) {
            return 0;
        }
        long currentTimeMillis = gamePaused
                ? pauseStartedAtMillis : System.currentTimeMillis();
        return Math.max(0,
                sessionLimitMillis
                        - (currentTimeMillis - startTimeMillis));
    }

    private void togglePause(GamePanel gamePanel) {
        if (!gameStarted || gameFinished) {
            return;
        }
        if (!gamePaused) {
            gamePaused = true;
            pauseStartedAtMillis = System.currentTimeMillis();
            fallTimer.stop();
            spawnTimer.stop();
            gamePanel.setPauseButtonText("繼續");
            message = "已暫停";
        } else {
            startTimeMillis += System.currentTimeMillis() - pauseStartedAtMillis;
            pauseStartedAtMillis = 0;
            gamePaused = false;
            fallTimer.start();
            spawnTimer.start();
            gamePanel.setPauseButtonText("暫停");
            message = "";
        }
        gamePanel.repaint();
    }

    private void finishGame(GamePanel gamePanel) {
        if (!gameStarted || gameFinished || remainingTimeMillis() > 0) {
            return;
        }
        gameFinished = true;
        gamePaused = false;
        endTimeMillis = startTimeMillis + sessionLimitMillis;
        fallTimer.stop();
        spawnTimer.stop();
        prioritizedCharactersForNextGame.addAll(
                gamePanel.getVisibleCharactersInReadingOrder());
        gamePanel.setDurationSelectionEnabled(true);
        gamePanel.setDifficultySelectionEnabled(true);
        gamePanel.setPauseButtonEnabled(false);
        message = "時間到！";
        gamePanel.repaint();
    }

    private static void exitApplication() {
        Runtime.getRuntime().halt(0);
    }

    private static int scaledSize(int size) {
        return (int) Math.round(size * UI_SCALE);
    }

    private static int scaledFontSize(int size) {
        return Math.max(1, (int) Math.round(size * UI_SCALE * TEXT_SCALE));
    }

    private static int fontSize(int size) {
        return Math.max(1, Math.round(size * TEXT_SCALE));
    }

    private static final class RoundedGameButton extends JPanel {
        private static final int CORNER_RADIUS = 12;
        private final List<ActionListener> actionListeners = new ArrayList<>();
        private String text;
        private boolean pressed;

        private RoundedGameButton(String text) {
            this.text = text;
            setOpaque(false);
            setBackground(new Color(48, 48, 48));
            setForeground(new Color(240, 240, 240));
            setFocusable(false);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent event) {
                    pressed = isEnabled() && contains(event.getPoint());
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent event) {
                    boolean activate = pressed && isEnabled()
                            && contains(event.getPoint());
                    pressed = false;
                    repaint();
                    if (activate) {
                        ActionEvent actionEvent = new ActionEvent(
                                RoundedGameButton.this,
                                ActionEvent.ACTION_PERFORMED,
                                RoundedGameButton.this.text);
                        for (ActionListener listener : actionListeners) {
                            listener.actionPerformed(actionEvent);
                        }
                    }
                }
            });
        }

        private void addActionListener(ActionListener listener) {
            actionListeners.add(listener);
        }

        private void setText(String text) {
            this.text = text;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (pressed) {
                g2.setColor(new Color(56, 76, 100));
            } else {
                g2.setPaint(new java.awt.GradientPaint(
                        0, 0, new Color(58, 72, 90),
                        0, getHeight(), new Color(38, 38, 38)));
            }
            g2.fillRoundRect(0, 0, getWidth(), getHeight(),
                    CORNER_RADIUS, CORNER_RADIUS);
            g2.setFont(getFont());
            g2.setColor(isEnabled()
                    ? getForeground() : getForeground().darker());
            FontMetrics metrics = g2.getFontMetrics();
            int textX = (getWidth() - metrics.stringWidth(text)) / 2;
            int textY = (getHeight() - metrics.getHeight()) / 2
                    + metrics.getAscent();
            g2.drawString(text, textX, textY);
            g2.dispose();
        }
    }

    private final class GamePanel extends JPanel implements InputMethodRequests {
        private final RoundedGameButton endButton = new RoundedGameButton("結束");
        private final RoundedGameButton pauseButton = new RoundedGameButton("暫停");
        private final RoundedGameButton restartButton =
                new RoundedGameButton("重新開始");
        private final JSlider soundSlider = new JSlider(0, 100, 50);
        private final JComboBox<String> difficultySelector =
                new JComboBox<>(DIFFICULTY_OPTIONS);
        private final JComboBox<String> durationSelector =
                new JComboBox<>(SESSION_LIMIT_OPTIONS);
        private final RandomCharacterTable characterTable =
                new RandomCharacterTable(COMMON_CHARACTER_POOL);
        private final FontCache fontCache;
        private final List<List<FallingCharacter>> horizontalBuckets;
        private String inputComposition = "";
        private Runnable endAction = () -> {};
        private Runnable startAction = () -> {};
        private Runnable restartAction = () -> {};

        private GamePanel() {
            setLayout(null);
            setPreferredSize(new Dimension(
                    scaledSize(WINDOW_WIDTH), scaledSize(WINDOW_HEIGHT)));
            setBackground(new Color(12, 12, 12));
            setFocusable(true);
            enableInputMethods(true);
            characterTable.reset(
                    DIFFICULTY_CHARACTER_COUNTS[difficultyIndex]);
            fontCache = new FontCache(
                    getFontMetrics(chineseFont),
                    COMMON_CHARACTER_POOL.characters);
            int bucketCount = (PLAY_WIDTH + HORIZONTAL_BUCKET_WIDTH - 1)
                    / HORIZONTAL_BUCKET_WIDTH;
            horizontalBuckets = new ArrayList<>(bucketCount);
            for (int i = 0; i < bucketCount; i++) {
                horizontalBuckets.add(new ArrayList<>());
            }

            setActionButtonBounds(endButton,
                    844 + (36 - ACTION_BUTTON_HEIGHT) / 2);
            endButton.setFont(new Font("Microsoft JhengHei", Font.PLAIN,
                    scaledFontSize(14)));
            endButton.setFocusable(false);
            endButton.addActionListener(event -> endAction.run());
            add(endButton);

            setActionButtonBounds(pauseButton,
                    844 + (36 - ACTION_BUTTON_HEIGHT) / 2
                            - ACTION_BUTTON_HEIGHT - ACTION_BUTTON_GAP);
            pauseButton.setFont(new Font("Microsoft JhengHei", Font.PLAIN,
                    scaledFontSize(14)));
            pauseButton.setFocusable(false);
            pauseButton.setEnabled(false);
            pauseButton.addActionListener(event -> togglePause(this));
            add(pauseButton);

            setActionButtonBounds(restartButton,
                    844 + (36 - ACTION_BUTTON_HEIGHT) / 2
                            - 2 * (ACTION_BUTTON_HEIGHT + ACTION_BUTTON_GAP));
            restartButton.setFont(new Font("Microsoft JhengHei", Font.PLAIN,
                    scaledFontSize(14)));
            restartButton.setFocusable(false);
            restartButton.addActionListener(event -> restartAction.run());
            add(restartButton);
            setComponentZOrder(endButton, 0);

            durationSelector.setBounds(
                    scaledSize(PLAY_WIDTH + (SIDE_PANEL_WIDTH - MENU_WIDTH) / 2),
                    scaledSize(565), scaledSize(MENU_WIDTH), scaledSize(34));
            durationSelector.setSelectedIndex(1);
            durationSelector.setFont(new Font("Microsoft JhengHei",
                    Font.PLAIN, scaledFontSize(16)));
            durationSelector.setBackground(new Color(38, 38, 38));
            durationSelector.setForeground(new Color(240, 240, 240));
            durationSelector.setBorder(javax.swing.BorderFactory.createLineBorder(
                    new Color(80, 80, 80)));
            durationSelector.setFocusable(false);
            durationSelector.setRenderer(new DefaultListCellRenderer() {
                @Override
                public Component getListCellRendererComponent(
                        JList<?> list, Object value, int index,
                        boolean isSelected, boolean cellHasFocus) {
                    super.getListCellRendererComponent(
                            list, value, index, isSelected, cellHasFocus);
                    setBackground(isSelected
                            ? new Color(50, 80, 120)
                            : new Color(38, 38, 38));
                    setForeground(new Color(240, 240, 240));
                    setHorizontalAlignment(SwingConstants.CENTER);
                    return this;
                }
            });
            durationSelector.addActionListener(event -> {
                int selectedIndex = durationSelector.getSelectedIndex();
                if (selectedIndex >= 0) {
                    sessionLimitMillis =
                            SESSION_LIMIT_OPTIONS_MS[selectedIndex];
                    repaint();
                }
            });
            add(durationSelector);

            difficultySelector.setBounds(
                    scaledSize(PLAY_WIDTH + (SIDE_PANEL_WIDTH - MENU_WIDTH) / 2),
                    scaledSize(465), scaledSize(MENU_WIDTH), scaledSize(34));
            difficultySelector.setSelectedIndex(difficultyIndex);
            difficultySelector.setFont(new Font("Microsoft JhengHei",
                    Font.PLAIN, scaledFontSize(16)));
            difficultySelector.setBackground(new Color(38, 38, 38));
            difficultySelector.setForeground(new Color(240, 240, 240));
            difficultySelector.setBorder(javax.swing.BorderFactory.createLineBorder(
                    new Color(80, 80, 80)));
            difficultySelector.setFocusable(false);
            difficultySelector.setRenderer(new DefaultListCellRenderer() {
                @Override
                public Component getListCellRendererComponent(
                        JList<?> list, Object value, int index,
                        boolean isSelected, boolean cellHasFocus) {
                    super.getListCellRendererComponent(
                            list, value, index, isSelected, cellHasFocus);
                    setBackground(isSelected
                            ? new Color(50, 80, 120)
                            : new Color(38, 38, 38));
                    setForeground(new Color(240, 240, 240));
                    setHorizontalAlignment(SwingConstants.CENTER);
                    return this;
                }
            });
            difficultySelector.addActionListener(event -> {
                int selectedIndex = difficultySelector.getSelectedIndex();
                if (selectedIndex < 0 || selectedIndex == difficultyIndex) {
                    return;
                }
                difficultyIndex = selectedIndex;
                characterTable.reset(
                        DIFFICULTY_CHARACTER_COUNTS[difficultyIndex]);
                prioritizedCharactersForNextGame.clear();
                if (gameStarted || gameFinished) {
                    restartGame(this);
                } else {
                    resetGame();
                }
            });
            add(difficultySelector);

            int sliderWidth = 110;
            soundSlider.setBounds(
                    scaledSize(PLAY_WIDTH + (SIDE_PANEL_WIDTH - sliderWidth) / 2),
                    scaledSize(655),
                    scaledSize(sliderWidth), scaledSize(50));
            soundSlider.setFocusable(false);
            soundSlider.setOpaque(false);
            soundSlider.setForeground(new Color(90, 160, 255));
            soundSlider.setBackground(new Color(12, 12, 12));
            soundSlider.setMinorTickSpacing(10);
            soundSlider.setMajorTickSpacing(50);
            soundSlider.setPaintTicks(true);
            soundSlider.addChangeListener(event ->
                    soundVolume = soundSlider.getValue() / 100.0);
            add(soundSlider);

            addInputMethodListener(new InputMethodListener() {
                @Override
                public void inputMethodTextChanged(InputMethodEvent event) {
                    AttributedCharacterIterator text = event.getText();
                    StringBuilder composition = new StringBuilder();
                    if (text != null) {
                        int index = text.getBeginIndex();
                        int end = text.getEndIndex();
                        int committedCount = event.getCommittedCharacterCount();
                        while (index < end && committedCount > 0) {
                            text.setIndex(index++);
                            handleTypedCharacter(text.current());
                            committedCount--;
                        }
                        while (index < end) {
                            text.setIndex(index++);
                            composition.append(text.current());
                        }
                    }
                    inputComposition = composition.toString();
                    repaint();
                }

                @Override
                public void caretPositionChanged(InputMethodEvent event) {
                    repaint();
                }
            });

            addKeyListener(new KeyAdapter() {
                @Override
                public void keyTyped(KeyEvent event) {
                    handleTypedCharacter(event.getKeyChar());
                }
            });
        }

        private void setActionButtonBounds(RoundedGameButton button, int y) {
            button.setBounds(
                    scaledSize(PLAY_WIDTH + (SIDE_PANEL_WIDTH - ACTION_BUTTON_WIDTH) / 2),
                    scaledSize(y),
                    scaledSize(ACTION_BUTTON_WIDTH),
                    scaledSize(ACTION_BUTTON_HEIGHT));
        }

        private void handleTypedCharacter(char typed) {
            if (Character.isISOControl(typed)) {
                return;
            }
            if (typed == ' ') {
                startAction.run();
                return;
            }
            if (!gameStarted) {
                return;
            }
            if (gamePaused) {
                return;
            }
            if (gameStarted && remainingTimeMillis() <= 0) {
                finishGame(this);
                return;
            }
            boolean removed = false;
            for (int i = fallingCharacters.size() - 1; i >= 0; i--) {
                FallingCharacter character = fallingCharacters.get(i);
                if (character.value == typed) {
                    releaseCharactersAbove(character);
                    fallingCharacters.remove(i);
                    startFlyingAnimation(character);
                    playCorrectSound();
                    score++;
                    message = "答對了：" + typed;
                    removed = true;
                    break;
                }
            }

            if (!removed) {
                missed++;
                message = "沒有這個字：" + typed;
                playWrongSound();
            }
            repaint();
        }

        private void releaseCharactersAbove(FallingCharacter support) {
            List<FallingCharacter> releasedSupports = new ArrayList<>();
            Set<FallingCharacter> releasedCharacters = new HashSet<>();
            releasedSupports.add(support);
            releasedCharacters.add(support);

            for (int i = 0; i < releasedSupports.size(); i++) {
                FallingCharacter releasedSupport = releasedSupports.get(i);
                for (FallingCharacter character : fallingCharacters) {
                    if (character.y < releasedSupport.y
                            && horizontalOverlap(character, releasedSupport)
                            && releasedCharacters.add(character)) {
                        character.settled = false;
                        releasedSupports.add(character);
                    }
                }
            }
        }

        private void startFlyingAnimation(FallingCharacter character) {
            int direction = random.nextBoolean() ? -1 : 1;
            flyingCharacters.add(new FlyingCharacter(
                    character.value, character.x, character.y,
                    character.width, character.height, direction));
        }

        @Override
        public InputMethodRequests getInputMethodRequests() {
            return this;
        }

        @Override
        public Rectangle getTextLocation(TextHitInfo offset) {
            if (!isShowing()) {
                return new Rectangle();
            }

            Point screenLocation = getLocationOnScreen();
            FontMetrics metrics = getFontMetrics(chineseFont);
            int baselineY = compositionBarY() + compositionBarHeight()
                    + metrics.getAscent() + 6;
            int logicalX = PLAY_WIDTH + SIDE_PANEL_WIDTH / 2;
            return new Rectangle(
                    screenLocation.x + scaledSize(logicalX),
                    screenLocation.y + scaledSize(baselineY - metrics.getAscent()),
                    1, scaledSize(metrics.getHeight()));
        }

        @Override
        public TextHitInfo getLocationOffset(int x, int y) {
            if (!isShowing()) {
                return null;
            }

            Point screenLocation = getLocationOnScreen();
            double logicalX = (x - screenLocation.x) / UI_SCALE;
            double logicalY = (y - screenLocation.y) / UI_SCALE;
            if (logicalX < compositionBarX()
                    || logicalX > compositionBarX() + compositionBarWidth()
                    || logicalY < compositionBarY()
                    || logicalY > compositionBarY() + compositionBarHeight()) {
                return null;
            }
            return TextHitInfo.leading(inputComposition.length());
        }

        @Override
        public int getInsertPositionOffset() {
            return 0;
        }

        @Override
        public AttributedCharacterIterator getCommittedText(
                int beginIndex, int endIndex,
                AttributedCharacterIterator.Attribute[] attributes) {
            return new AttributedString("").getIterator();
        }

        @Override
        public int getCommittedTextLength() {
            return 0;
        }

        @Override
        public AttributedCharacterIterator cancelLatestCommittedText(
                AttributedCharacterIterator.Attribute[] attributes) {
            return null;
        }

        @Override
        public AttributedCharacterIterator getSelectedText(
                AttributedCharacterIterator.Attribute[] attributes) {
            return new AttributedString("").getIterator();
        }

        private void setEndAction(Runnable action) {
            endAction = action;
        }

        private void setStartAction(Runnable action) {
            startAction = action;
        }

        private void setRestartAction(Runnable action) {
            restartAction = action;
        }

        private void setDurationSelectionEnabled(boolean enabled) {
            durationSelector.setEnabled(enabled);
        }

        private void setDifficultySelectionEnabled(boolean enabled) {
            difficultySelector.setEnabled(enabled);
        }

        private void setPauseButtonText(String text) {
            pauseButton.setText(text);
        }

        private void setPauseButtonEnabled(boolean enabled) {
            pauseButton.setEnabled(enabled);
        }

        private void resetGame() {
            fallingCharacters.clear();
            flyingCharacters.clear();
            characterTable.reset();
            score = 0;
            missed = 0;
            message = "";
            inputComposition = "";
            repaint();
        }

        private void spawnCharacter() {
            Character randomCharacter = prioritizedCharactersForNextGame.isEmpty()
                    ? characterTable.select(random)
                    : characterTable.select(
                            prioritizedCharactersForNextGame.removeFirst());
            if (randomCharacter == null) {
                return;
            }
            char value = randomCharacter;
            int boxWidth = fontCache.getBoxWidth(value);
            int boxHeight = fontCache.getBoxHeight();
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

        private List<Character> getVisibleCharactersInReadingOrder() {
            List<FallingCharacter> visibleCharacters = new ArrayList<>();
            for (FallingCharacter character : fallingCharacters) {
                if (character.y + character.height > 0
                        && character.y < WINDOW_HEIGHT) {
                    visibleCharacters.add(character);
                }
            }
            visibleCharacters.sort(
                    Comparator.comparingInt((FallingCharacter character) ->
                            character.y)
                            .thenComparingInt(character -> character.x));

            List<Character> values =
                    new ArrayList<>(visibleCharacters.size());
            for (FallingCharacter character : visibleCharacters) {
                values.add(character.value);
            }
            return values;
        }

        private void spawnCharacters(int count) {
            for (int i = 0; i < count; i++) {
                spawnCharacter();
            }
        }

        private void moveCharacters() {
            int floorY = WINDOW_HEIGHT - BOTTOM_MARGIN;
            double fallSpeed = currentFallSpeed();
            int bucketCount = horizontalBuckets.size();
            for (List<FallingCharacter> bucket : horizontalBuckets) {
                bucket.clear();
            }

            for (FallingCharacter character : fallingCharacters) {
                int startBucket = Math.max(0,
                        character.x / HORIZONTAL_BUCKET_WIDTH);
                int endBucket = Math.min(bucketCount - 1,
                        (character.x + character.width - 1)
                                / HORIZONTAL_BUCKET_WIDTH);
                for (int bucket = startBucket; bucket <= endBucket; bucket++) {
                    horizontalBuckets.get(bucket).add(character);
                }
            }

            for (FallingCharacter character : fallingCharacters) {
                if (character.settled) {
                    continue;
                }

                int targetY = floorY - character.height;
                boolean stableSupport = true;
                int startBucket = Math.max(0,
                        character.x / HORIZONTAL_BUCKET_WIDTH);
                int endBucket = Math.min(bucketCount - 1,
                        (character.x + character.width - 1)
                                / HORIZONTAL_BUCKET_WIDTH);
                for (int bucket = startBucket; bucket <= endBucket; bucket++) {
                    for (FallingCharacter other
                            : horizontalBuckets.get(bucket)) {
                        if (other == character
                                || !horizontalOverlap(character, other)) {
                            continue;
                        }

                        int characterBottom =
                                character.y + character.height;
                        if (other.y >= characterBottom) {
                            int otherTargetY = other.y - character.height;
                            if (otherTargetY < targetY) {
                                targetY = otherTargetY;
                                stableSupport = other.settled;
                            } else if (otherTargetY == targetY
                                    && other.settled) {
                                stableSupport = true;
                            }
                        }
                    }
                }

                character.fallAccumulator += fallSpeed;
                int fallDistance = (int) character.fallAccumulator;
                character.fallAccumulator -= fallDistance;
                character.y = Math.min(
                        character.y + fallDistance, targetY);
                if (stableSupport && character.y == targetY) {
                    character.settled = true;
                }
            }
        }

        private double currentFallSpeed() {
            long elapsedMillis =
                    System.currentTimeMillis() - startTimeMillis;
            double progress = Math.min(1.0,
                    Math.max(0.0,
                            elapsedMillis / (double) sessionLimitMillis));
            return INITIAL_FALL_SPEED
                    + (MAX_FALL_SPEED - INITIAL_FALL_SPEED) * progress;
        }

        private void moveFlyingCharacters() {
            for (int i = flyingCharacters.size() - 1; i >= 0; i--) {
                FlyingCharacter character = flyingCharacters.get(i);
                character.x += character.direction * FLY_SPEED;
                character.y -= FLY_RISE_SPEED;
                character.alpha -= 0.015f;

                if (character.x + character.width < 0
                        || character.x > PLAY_WIDTH) {
                    flyingCharacters.remove(i);
                }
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
            g2.scale(UI_SCALE, UI_SCALE);

            if (!gameStarted) {
                g2.setFont(averageFont);
                g2.setColor(new Color(245, 245, 245));
                drawCenteredText(g2, "按空白鍵開始",
                        WINDOW_WIDTH / 2, WINDOW_HEIGHT / 2);
            }

            int floorY = WINDOW_HEIGHT - BOTTOM_MARGIN;
            g2.setColor(new Color(20, 20, 20));
            g2.fillRect(PLAY_WIDTH, 0, SIDE_PANEL_WIDTH, WINDOW_HEIGHT);
            g2.setColor(new Color(60, 60, 60));
            g2.drawLine(PLAY_WIDTH, 0, PLAY_WIDTH, WINDOW_HEIGHT);

            g2.setColor(new Color(60, 60, 60));
            g2.drawLine(0, floorY, PLAY_WIDTH, floorY);

            g2.setColor(new Color(220, 220, 220));
            g2.setFont(statusFont);
            g2.drawString("正確：" + score, 18, WINDOW_HEIGHT - 28);
            g2.drawString("錯誤：" + missed, 160, WINDOW_HEIGHT - 28);
            g2.drawString(message, 18, WINDOW_HEIGHT - 8);

            int sidePanelCenter = PLAY_WIDTH + SIDE_PANEL_WIDTH / 2;
            int infoFrameWidth = SIDE_PANEL_WIDTH - 26;
            int infoFrameX = PLAY_WIDTH + (SIDE_PANEL_WIDTH - infoFrameWidth) / 2;
            g2.setColor(new Color(80, 80, 80));
            g2.drawRect(infoFrameX, 20, infoFrameWidth, 100);
            g2.drawRect(infoFrameX, 130, infoFrameWidth, 120);
            g2.drawRect(infoFrameX, 615, infoFrameWidth, 115);

            g2.setColor(new Color(245, 245, 245));
            g2.setFont(titleFont.deriveFont(20f * TEXT_SCALE));
            drawCenteredText(g2, "倒數計時", sidePanelCenter, 54);
            g2.setFont(averageFont.deriveFont(28f * TEXT_SCALE));
            g2.setColor(new Color(100, 170, 255));
            long remainingSeconds = (remainingTimeMillis() + 999) / 1000;
            String countdown = String.format("%02d:%02d",
                    remainingSeconds / 60, remainingSeconds % 60);
            drawCenteredText(g2, countdown, sidePanelCenter, 98);
            g2.setFont(statusFont.deriveFont(16f * TEXT_SCALE));
            g2.setColor(new Color(190, 190, 190));
            drawCenteredText(g2, "遊戲時間", sidePanelCenter, 555);
            g2.setFont(titleFont.deriveFont(20f * TEXT_SCALE));
            g2.setColor(new Color(245, 245, 245));
            drawCenteredText(g2, "打字速度", sidePanelCenter, 164);
            g2.setFont(averageFont.deriveFont(28f * TEXT_SCALE));
            g2.setColor(new Color(100, 170, 255));
            drawCenteredText(g2,
                    String.format("%.1f", averageCharactersPerMinute()),
                    sidePanelCenter, 210);
            g2.setFont(statusFont.deriveFont(14f * TEXT_SCALE));
            g2.setColor(new Color(190, 190, 190));
            drawCenteredText(g2, "平均每分鐘字數", sidePanelCenter, 232);

            g2.setFont(statusFont.deriveFont(16f * TEXT_SCALE));
            g2.setColor(new Color(190, 190, 190));
            drawCenteredText(g2, "字庫難度", sidePanelCenter, 455);
            g2.setColor(new Color(80, 80, 80));
            int menuFrameWidth = MENU_WIDTH + 16;
            int menuFrameX = PLAY_WIDTH + (SIDE_PANEL_WIDTH - menuFrameWidth) / 2;
            g2.drawRect(menuFrameX, 460, menuFrameWidth, 44);
            g2.drawRect(menuFrameX, 560, menuFrameWidth, 44);
            g2.setFont(statusFont.deriveFont(14f * TEXT_SCALE));
            g2.setColor(new Color(220, 220, 220));
            drawCenteredText(g2, "聲音大小", sidePanelCenter, 640);

            g2.setFont(chineseFont);
            for (FallingCharacter character : fallingCharacters) {
                g2.setColor(new Color(32, 32, 32));
                g2.fillRoundRect(character.x, character.y,
                        character.width, character.height,
                        CHARACTER_CORNER_RADIUS, CHARACTER_CORNER_RADIUS);
                g2.setColor(new Color(100, 170, 255));
                g2.drawRoundRect(character.x, character.y,
                        character.width - 1, character.height - 1,
                        CHARACTER_CORNER_RADIUS, CHARACTER_CORNER_RADIUS);

                int textX = character.x
                        + (character.width
                        - fontCache.getCharacterWidth(character.value)) / 2;
                int textY = character.y + fontCache.getTextYOffset();
                g2.setColor(new Color(245, 245, 245));
                g2.drawString(String.valueOf(character.value), textX, textY);
            }

            for (FlyingCharacter character : flyingCharacters) {
                g2.setComposite(AlphaComposite.getInstance(
                        AlphaComposite.SRC_OVER, character.alpha));
                g2.setColor(new Color(32, 32, 32));
                g2.fillRoundRect(character.x, character.y,
                        character.width, character.height,
                        CHARACTER_CORNER_RADIUS, CHARACTER_CORNER_RADIUS);
                g2.setColor(new Color(100, 170, 255));
                g2.drawRoundRect(character.x, character.y,
                        character.width - 1, character.height - 1,
                        CHARACTER_CORNER_RADIUS, CHARACTER_CORNER_RADIUS);

                int textX = character.x
                        + (character.width
                        - fontCache.getCharacterWidth(character.value)) / 2;
                int textY = character.y + fontCache.getTextYOffset();
                g2.setColor(new Color(245, 245, 245));
                g2.drawString(String.valueOf(character.value), textX, textY);
            }
            g2.setComposite(AlphaComposite.SrcOver);

            if (!inputComposition.isEmpty()) {
                int compositionBarX = compositionBarX();
                int compositionBarY = compositionBarY();
                int compositionBarHeight = compositionBarHeight();
                int compositionBarWidth = compositionBarWidth();
                Font compositionLabelFont =
                        statusFont.deriveFont(14f * TEXT_SCALE);
                Font compositionTextFont =
                        statusFont.deriveFont(28f * TEXT_SCALE);
                FontMetrics compositionMetrics = getFontMetrics(
                        compositionTextFont);
                String visibleComposition = fitTextToWidth(
                        inputComposition, compositionMetrics,
                        compositionBarWidth - 16);
                g2.setColor(new Color(24, 24, 24));
                g2.fillRect(compositionBarX, compositionBarY,
                        compositionBarWidth, compositionBarHeight);
                g2.setColor(new Color(100, 170, 255));
                g2.drawRect(compositionBarX, compositionBarY,
                        compositionBarWidth, compositionBarHeight);
                g2.setFont(compositionLabelFont);
                g2.setColor(new Color(245, 245, 245));
                drawCenteredText(g2, "組字中",
                        compositionBarX + compositionBarWidth / 2,
                        compositionBarY + 23);
                g2.setFont(compositionTextFont);
                drawCenteredText(g2, visibleComposition,
                        compositionBarX + compositionBarWidth / 2,
                        compositionBarY + 59);
            }

            g2.dispose();
        }

        private void drawCenteredText(Graphics2D graphics, String text,
                                      int centerX, int baselineY) {
            int textX = centerX - graphics.getFontMetrics().stringWidth(text) / 2;
            graphics.drawString(text, textX, baselineY);
        }

        private int compositionBarX() {
            return PLAY_WIDTH + 12;
        }

        private int compositionBarWidth() {
            return SIDE_PANEL_WIDTH - 24;
        }

        private int compositionBarY() {
            return 330;
        }

        private int compositionBarHeight() {
            return 72;
        }

        private String fitTextToWidth(String text, FontMetrics metrics,
                                      int width) {
            String ellipsis = "…";
            int end = text.length();
            while (end > 0
                    && metrics.stringWidth(text.substring(0, end) + ellipsis)
                            > width) {
                end--;
            }
            return end < text.length()
                    ? text.substring(0, end) + ellipsis : text;
        }

        private double averageCharactersPerMinute() {
            long endMillis = gameFinished ? endTimeMillis
                    : gamePaused ? pauseStartedAtMillis : System.currentTimeMillis();
            long elapsedMillis = endMillis - startTimeMillis;
            if (elapsedMillis <= 0) {
                return 0.0;
            }
            return score * 60000.0 / elapsedMillis;
        }
    }

    private static void playCorrectSound() {
        SOUND_EXECUTOR.execute(() -> playTones(
                new int[]{880}, new int[]{150}));
    }

    private static void playWrongSound() {
        SOUND_EXECUTOR.execute(() -> playTones(
                new int[]{220, 150}, new int[]{100, 140}));
    }

    private static void playTones(int[] frequencies, int[] durationsMillis) {
        try {
            SourceDataLine line = (SourceDataLine) AudioSystem.getLine(
                    new javax.sound.sampled.DataLine.Info(
                            SourceDataLine.class, AUDIO_FORMAT));
            line.open(AUDIO_FORMAT);
            line.start();
            for (int i = 0; i < frequencies.length; i++) {
                byte[] tone = createTone(
                        frequencies[i], durationsMillis[i]);
                line.write(tone, 0, tone.length);
                if (i + 1 < frequencies.length) {
                    byte[] silence = new byte[
                            AUDIO_SAMPLE_RATE / 100 * 2];
                    line.write(silence, 0, silence.length);
                }
            }
            line.drain();
            line.stop();
            line.close();
        } catch (LineUnavailableException error) {
            System.err.println("無法播放音效：" + error.getMessage());
        }
    }

    private static byte[] createTone(int frequency, int durationMillis) {
        int sampleCount = AUDIO_SAMPLE_RATE * durationMillis / 1000;
        byte[] samples = new byte[sampleCount * 2];
        for (int i = 0; i < sampleCount; i++) {
            double envelope = Math.min(1.0,
                    Math.min(i / 400.0, (sampleCount - i) / 400.0));
            double value = Math.sin(2.0 * Math.PI * frequency * i
                    / AUDIO_SAMPLE_RATE) * envelope * 0.28 * soundVolume;
            short sample = (short) (value * Short.MAX_VALUE);
            samples[i * 2] = (byte) (sample & 0xff);
            samples[i * 2 + 1] = (byte) ((sample >> 8) & 0xff);
        }
        return samples;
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

    private static CharacterPool loadCommonCharacterPool() {
        try (InputStream input = keintest.class.getResourceAsStream(
                "/moe_common_4808_frequency.csv")) {
            if (input == null) {
                throw new IllegalStateException("找不到教育部常用字範本");
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(input, StandardCharsets.UTF_8))) {
                if (!"character,frequency".equals(reader.readLine())) {
                    throw new IllegalStateException(
                            "教育部常用字範本格式不正確");
                }

                char[] characters = new char[SOURCE_CHARACTER_COUNT];
                Set<Character> seen = new HashSet<>();
                String line;
                int index = 0;
                while ((line = reader.readLine()) != null) {
                    String[] columns = line.split(",", -1);
                    if (columns.length != 2
                            || columns[0].length() != 1
                            || !seen.add(columns[0].charAt(0))
                            || index >= SOURCE_CHARACTER_COUNT) {
                        throw new IllegalStateException(
                                "教育部常用字範本格式不正確");
                    }

                    long frequency = Long.parseLong(columns[1]);
                    if (frequency <= 0) {
                        throw new IllegalStateException(
                                "教育部常用字頻率不正確");
                    }
                    characters[index] = columns[0].charAt(0);
                    index++;
                }

                if (index != SOURCE_CHARACTER_COUNT) {
                    throw new IllegalStateException(
                            "教育部常用字範本數量不正確");
                }
                return new CharacterPool(characters);
            }
        } catch (NumberFormatException error) {
            throw new IllegalStateException(
                    "教育部常用字頻率格式不正確", error);
        } catch (IOException error) {
            throw new IllegalStateException(
                    "無法讀取教育部常用字範本", error);
        }
    }

    private static final class CharacterPool {
        private final char[] characters;

        private CharacterPool(char[] characters) {
            this.characters = characters;
        }
    }

    private static final class RandomCharacterTable {
        private final char[] characters;
        private final char[] originalCharacters;
        private int characterCount;
        private int remaining;

        private RandomCharacterTable(CharacterPool characterPool) {
            originalCharacters = characterPool.characters.clone();
            characters = originalCharacters.clone();
            characterCount = characters.length;
            remaining = characterCount;
        }

        private void reset() {
            reset(characterCount);
        }

        private void reset(int count) {
            if (count < 1 || count > originalCharacters.length) {
                throw new IllegalArgumentException("字庫數量超出範圍");
            }
            characterCount = count;
            System.arraycopy(originalCharacters, 0,
                    characters, 0, characterCount);
            remaining = characterCount;
        }

        private Character select(Random random) {
            if (remaining <= 0) {
                reset();
            }

            int selectedIndex = random.nextInt(remaining);
            char selectedCharacter = characters[selectedIndex];
            remaining--;
            characters[selectedIndex] = characters[remaining];
            return selectedCharacter;
        }

        private Character select(char prioritizedCharacter) {
            if (remaining <= 0) {
                reset();
            }

            for (int i = 0; i < remaining; i++) {
                if (characters[i] == prioritizedCharacter) {
                    remaining--;
                    characters[i] = characters[remaining];
                    break;
                }
            }
            return prioritizedCharacter;
        }
    }

    private static final class FontCache {
        private final int[] characterWidths;
        private final int boxHeight;
        private final int textYOffset;

        private FontCache(FontMetrics metrics, char[] characters) {
            characterWidths = new int[Character.MAX_VALUE + 1];
            for (char character : characters) {
                characterWidths[character] = metrics.charWidth(character);
            }
            boxHeight = metrics.getHeight() + 12;
            textYOffset = (boxHeight - metrics.getHeight()) / 2
                    + metrics.getAscent();
        }

        private int getCharacterWidth(char character) {
            return characterWidths[character];
        }

        private int getBoxWidth(char character) {
            return getCharacterWidth(character) + 18;
        }

        private int getBoxHeight() {
            return boxHeight;
        }

        private int getTextYOffset() {
            return textYOffset;
        }
    }

    private static final class FallingCharacter {
        private final char value;
        private final int width;
        private final int height;
        private int x;
        private int y;
        private double fallAccumulator;
        private boolean settled;

        private FallingCharacter(char value, int x, int y, int width, int height) {
            this.value = value;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    private static final class FlyingCharacter {
        private final char value;
        private final int width;
        private final int height;
        private final int direction;
        private int x;
        private int y;
        private float alpha = 1.0f;

        private FlyingCharacter(char value, int x, int y,
                                int width, int height, int direction) {
            this.value = value;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.direction = direction;
        }
    }
}
