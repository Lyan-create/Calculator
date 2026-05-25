package charmy;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.*;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("unused")
public class BaseCalculatorDashboard extends JFrame {

    private static final long serialVersionUID = 1L;

    // ── Font stack ────────────────────────────────────────
    // UI font: Inter → Segoe UI → SansSerif
    // Mono/result font: JetBrains Mono → Consolas → Monospaced
    private static final String UI_FONT   = resolveFont(new String[]{"Inter","Segoe UI","Helvetica Neue","SansSerif"});
    private static final String MONO_FONT = resolveFont(new String[]{"JetBrains Mono","Consolas","Cascadia Code","Monospaced"});

    private static String resolveFont(String[] candidates) {
        java.util.Set<String> available = new java.util.HashSet<>(
            java.util.Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : candidates) if (available.contains(f)) return f;
        return candidates[candidates.length - 1];
    }

    // ── Mutable theme colors (lerp-able) ─────────────────
    private Color BG, SIDEBAR_BG, SIDEBAR_SEL, CARD_BG, CARD_BORDER,
                  ACCENT, ACCENT_DIM, TXT_PRI, TXT_SEC, TXT_MUTED,
                  INP_BG, INP_BORDER, RES_BG, GREEN, RED,
                  OP_INACTIVE, OP_BORDER;
    // target colors (for cross-fade)
    private Color tBG, tSIDEBAR_BG, tSIDEBAR_SEL, tCARD_BG, tCARD_BORDER,
                  tACCENT, tACCENT_DIM, tTXT_PRI, tTXT_SEC, tTXT_MUTED,
                  tINP_BG, tINP_BORDER, tRES_BG, tGREEN, tRED,
                  tOP_INACTIVE, tOP_BORDER;
    private boolean isDark = true;
    private Timer   themeFadeTimer;
    private float   themeFadeT = 1f;   // 0→1 interpolation progress

    // ── Logic ─────────────────────────────────────────────
    private final BaseConverter  converter = new BaseConverter();
    private final HistoryManager history   = new HistoryManager();

    // ── Arithmetic widgets ────────────────────────────────
    private final JTextField in1          = new JTextField();
    private final JTextField in2          = new JTextField();
    private final JComboBox<String> b1    = new JComboBox<>(new String[]{"2","8","10","16"});
    private final JComboBox<String> b2    = new JComboBox<>(new String[]{"2","8","10","16"});
    private final JComboBox<String> rBase = new JComboBox<>(new String[]{"2","8","10","16"});
    private String selectedOp             = "+";
    private final JButton[] opBtns        = new JButton[4];
    private final float[]   opScale       = {1f, 1f, 1f, 1f};  // spring scale per button
    private final JLabel    outArith      = new JLabel(" ");
    private final JLabel    exprLabel     = new JLabel(" ");
    private final JLabel    validIn1      = new JLabel(" ");
    private final JLabel    validIn2      = new JLabel(" ");

    // ── Conversion widgets ────────────────────────────────
    private final JTextField convIn       = new JTextField();
    private final JComboBox<String> fb    = new JComboBox<>(new String[]{"2","8","10","16"});
    private final JComboBox<String> tb    = new JComboBox<>(new String[]{"2","8","10","16"});
    private final JLabel    outConv       = new JLabel(" ");
    private final JLabel    validConv     = new JLabel(" ");

    // ── Result counter animation ──────────────────────────
    private Timer  counterTimer;
    private String counterTarget = "";
    private String counterCurrent= "";
    private int    counterStep   = 0;
    private int    counterTotal  = 0;
    private boolean counterIsArith = true;

    // ── Ripple on Calculate btn ───────────────────────────
    private float  rippleAlpha  = 0f;
    private float  rippleRadius = 0f;
    private int    rippleCx, rippleCy;
    private JPanel rippleHost;       // reference set when calc card built

    // ── Nav hover animation ───────────────────────────────
    private final java.util.Map<JLabel, Float> navHoverT = new java.util.HashMap<>();
    private Timer navHoverTimer;

    // ── Card slide-in animation ───────────────────────────
    private float  cardSlideT  = 1f;
    private float  cardAlphaT  = 1f;
    private JPanel slideTarget;
    private Timer  cardSlideTimer;

    // ── Chrome ────────────────────────────────────────────
    private JPanel     mainCards;
    private CardLayout cardLayout   = new CardLayout();
    private JLabel     statusBar;
    private JLabel     navArith, navConv, navHistory;
    private JLabel     breadcrumb;
    private JLabel     themeLabel;
    private JButton    calcBtn, convBtn;
    private String     activeNav   = "ARITH";

    // ── Themed component registries ───────────────────────
    private final List<JComponent>        allPanels = new ArrayList<>();
    private final List<JLabel>            allLabels = new ArrayList<>();
    private final List<JTextField>        allFields = new ArrayList<>();
    private final List<JComboBox<String>> allCombos = new ArrayList<>();

    // =====================================================
    public BaseCalculatorDashboard() {
        setTitle("BaseCalc // charmy");
        setSize(960, 660);
        setMinimumSize(new Dimension(820, 560));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) {}
        loadDark();
        snapCurrentToTarget();   // no fade on first load
        buildUI();
        setupKeyboardShortcuts();
        setupLiveValidation();
        startNavHoverTimer();
        setVisible(true);
        animateCardIn(mainCards.getComponent(0));
    }

    // ── Palettes ──────────────────────────────────────────
    private void loadDarkIntoTarget() {
        tBG          = new Color(13,  17,  28);
        tSIDEBAR_BG  = new Color(18,  22,  36);
        tSIDEBAR_SEL = new Color(30,  40,  70);
        tCARD_BG     = new Color(22,  28,  45);
        tCARD_BORDER = new Color(38,  50,  85);
        tACCENT      = new Color(56, 149, 253);
        tACCENT_DIM  = new Color(30,  90, 180);
        tTXT_PRI     = new Color(215, 228, 255);
        tTXT_SEC     = new Color(100, 130, 185);
        tTXT_MUTED   = new Color(60,  85, 135);
        tINP_BG      = new Color(14,  19,  35);
        tINP_BORDER  = new Color(42,  58, 100);
        tRES_BG      = new Color(10,  14,  28);
        tGREEN       = new Color(0,  230, 130);
        tRED         = new Color(255, 80,  80);
        tOP_INACTIVE = new Color(28,  36,  60);
        tOP_BORDER   = new Color(50,  68, 115);
    }
    private void loadLightIntoTarget() {
        tBG          = new Color(240, 243, 252);
        tSIDEBAR_BG  = new Color(255, 255, 255);
        tSIDEBAR_SEL = new Color(220, 232, 255);
        tCARD_BG     = new Color(255, 255, 255);
        tCARD_BORDER = new Color(200, 215, 240);
        tACCENT      = new Color(30,  110, 230);
        tACCENT_DIM  = new Color(180, 210, 255);
        tTXT_PRI     = new Color(20,  30,  70);
        tTXT_SEC     = new Color(80, 110, 160);
        tTXT_MUTED   = new Color(150, 170, 210);
        tINP_BG      = new Color(248, 250, 255);
        tINP_BORDER  = new Color(190, 210, 240);
        tRES_BG      = new Color(235, 242, 255);
        tGREEN       = new Color(0,  160,  90);
        tRED         = new Color(200,  40,  40);
        tOP_INACTIVE = new Color(225, 232, 250);
        tOP_BORDER   = new Color(190, 210, 240);
    }
    private void loadDark() { loadDarkIntoTarget();  snapCurrentToTarget(); }
    private void loadLight(){ loadLightIntoTarget(); snapCurrentToTarget(); }

    private void snapCurrentToTarget() {
        BG=tBG; SIDEBAR_BG=tSIDEBAR_BG; SIDEBAR_SEL=tSIDEBAR_SEL;
        CARD_BG=tCARD_BG; CARD_BORDER=tCARD_BORDER; ACCENT=tACCENT; ACCENT_DIM=tACCENT_DIM;
        TXT_PRI=tTXT_PRI; TXT_SEC=tTXT_SEC; TXT_MUTED=tTXT_MUTED;
        INP_BG=tINP_BG; INP_BORDER=tINP_BORDER; RES_BG=tRES_BG;
        GREEN=tGREEN; RED=tRED; OP_INACTIVE=tOP_INACTIVE; OP_BORDER=tOP_BORDER;
    }

    // ── Color interpolation helpers ───────────────────────
    private Color lerp(Color a, Color b, float t) {
        float s = 1f - t;
        return new Color(
            clamp((int)(a.getRed()  *s + b.getRed()  *t)),
            clamp((int)(a.getGreen()*s + b.getGreen()*t)),
            clamp((int)(a.getBlue() *s + b.getBlue() *t))
        );
    }
    private int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    private void lerpAllToTarget(float t) {
        BG          = lerp(BG,          tBG,          t);
        SIDEBAR_BG  = lerp(SIDEBAR_BG,  tSIDEBAR_BG,  t);
        SIDEBAR_SEL = lerp(SIDEBAR_SEL, tSIDEBAR_SEL, t);
        CARD_BG     = lerp(CARD_BG,     tCARD_BG,     t);
        CARD_BORDER = lerp(CARD_BORDER, tCARD_BORDER, t);
        ACCENT      = lerp(ACCENT,      tACCENT,      t);
        ACCENT_DIM  = lerp(ACCENT_DIM,  tACCENT_DIM,  t);
        TXT_PRI     = lerp(TXT_PRI,     tTXT_PRI,     t);
        TXT_SEC     = lerp(TXT_SEC,     tTXT_SEC,     t);
        TXT_MUTED   = lerp(TXT_MUTED,   tTXT_MUTED,   t);
        INP_BG      = lerp(INP_BG,      tINP_BG,      t);
        INP_BORDER  = lerp(INP_BORDER,  tINP_BORDER,  t);
        RES_BG      = lerp(RES_BG,      tRES_BG,      t);
        GREEN       = lerp(GREEN,       tGREEN,       t);
        RED         = lerp(RED,         tRED,         t);
        OP_INACTIVE = lerp(OP_INACTIVE, tOP_INACTIVE, t);
        OP_BORDER   = lerp(OP_BORDER,   tOP_BORDER,   t);
    }

    // ── Easing ────────────────────────────────────────────
    private float easeOutCubic(float t) { return 1 - (float)Math.pow(1-t, 3); }
    private float easeOutElastic(float t) {
        if (t == 0 || t == 1) return t;
        return (float)(Math.pow(2,-10*t) * Math.sin((t*10-0.75)*(2*Math.PI)/3) + 1);
    }

    // =====================================================
    // Build UI
    // =====================================================
    private void buildUI() {
        JPanel root = trackPanel(new JPanel(new BorderLayout(0,0)));
        setContentPane(root);
        root.add(buildSidebar(), BorderLayout.WEST);
        JPanel right = trackPanel(new JPanel(new BorderLayout(0,0)));
        right.add(buildTopBar(),    BorderLayout.NORTH);
        right.add(buildContent(),   BorderLayout.CENTER);
        right.add(buildStatusBar(), BorderLayout.SOUTH);
        root.add(right, BorderLayout.CENTER);
        applyTheme();
    }

    // ── Sidebar ───────────────────────────────────────────
    private JPanel buildSidebar() {
        JPanel sb = new JPanel();
        sb.setLayout(new BoxLayout(sb, BoxLayout.Y_AXIS));
        sb.setPreferredSize(new Dimension(180, 0));
        sb.putClientProperty("role","sidebar");
        allPanels.add(sb);

        // Logo
        JPanel logoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        logoRow.setOpaque(false);
        logoRow.setMaximumSize(new Dimension(180, 72));
        logoRow.setBorder(BorderFactory.createEmptyBorder(20, 14, 20, 14));

        JPanel iconBox = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(ACCENT);
                g2.fillRoundRect(0,0,getWidth(),getHeight(),10,10);
                g2.setColor(Color.WHITE);
                g2.setFont(new Font(UI_FONT, Font.BOLD, 17));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString("B",(getWidth()-fm.stringWidth("B"))/2,
                    (getHeight()+fm.getAscent()-fm.getDescent())/2);
                g2.dispose();
            }
        };
        iconBox.setOpaque(false);
        iconBox.setPreferredSize(new Dimension(38,38));
        iconBox.setMaximumSize(new Dimension(38,38));

        JPanel nb = new JPanel(); nb.setOpaque(false);
        nb.setLayout(new BoxLayout(nb, BoxLayout.Y_AXIS));
        JLabel n1 = new JLabel("BaseCalc");
        n1.setFont(new Font(UI_FONT, Font.BOLD, 14));
        JLabel n2 = new JLabel("v2.0 // charmy");
        n2.setFont(new Font(UI_FONT, Font.PLAIN, 10));
        n1.putClientProperty("role","appname"); allLabels.add(n1);
        n2.putClientProperty("role","muted");   allLabels.add(n2);
        nb.add(n1); nb.add(n2);
        logoRow.add(iconBox); logoRow.add(nb);
        sb.add(logoRow);

        sb.add(makeSideDivider());
        sb.add(makeSideSection("MODULES"));
        navArith   = makeNavLabel("⊕  Arithmetic",  "ARITH",   true);
        navConv    = makeNavLabel("⇄  Conversion",   "CONV",    false);
        navHistory = makeNavLabel("◷  History",      "HISTORY", false);
        sb.add(navArith); sb.add(navConv); sb.add(navHistory);
        sb.add(makeSideDivider());
        sb.add(makeSideSection("OPTIONS"));
        themeLabel = makeNavLabel("◑  Toggle Theme", "THEME",  false);
        sb.add(themeLabel);
        sb.add(makeNavLabel("↓  Export History","EXPORT",false));
        sb.add(Box.createVerticalGlue());

        JLabel path = new JLabel("/arith");
        path.setFont(new Font(MONO_FONT, Font.PLAIN, 10));
        path.setBorder(BorderFactory.createEmptyBorder(0,18,14,0));
        path.setAlignmentX(LEFT_ALIGNMENT);
        path.putClientProperty("role","muted"); allLabels.add(path);
        sb.add(path);
        return sb;
    }

    private Component makeSideDivider() {
        JPanel d = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(CARD_BORDER);
                g.fillRect(0,0,getWidth(),getHeight());
            }
        };
        d.setMaximumSize(new Dimension(180,1));
        d.setPreferredSize(new Dimension(180,1));
        d.putClientProperty("role","divider");
        allPanels.add(d);
        return d;
    }

    private JLabel makeSideSection(String text) {
        JLabel l = new JLabel(text);
        l.setFont(new Font(UI_FONT, Font.BOLD, 9));
        l.setBorder(BorderFactory.createEmptyBorder(10,18,4,18));
        l.setAlignmentX(LEFT_ALIGNMENT);
        l.putClientProperty("role","muted"); allLabels.add(l);
        return l;
    }

    private JLabel makeNavLabel(String text, String key, boolean active) {
        navHoverT.put(null, 0f); // placeholder; real entry set below
        JLabel l = new JLabel(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean isActive = Boolean.TRUE.equals(getClientProperty("active"));
                float ht = navHoverT.getOrDefault(this, 0f);

                // Hover highlight (animated slide from left)
                if (ht > 0 || isActive) {
                    float alpha = isActive ? 1f : ht * 0.5f;
                    Color bg = isActive ? SIDEBAR_SEL : new Color(
                        SIDEBAR_SEL.getRed(), SIDEBAR_SEL.getGreen(), SIDEBAR_SEL.getBlue(),
                        (int)(80 * ht));
                    g2.setColor(bg);
                    // Slide in from left: width = lerp(0, full, ht)
                    int w = isActive ? getWidth() : (int)(getWidth() * easeOutCubic(ht));
                    g2.fillRect(0, 0, w, getHeight());
                }
                // Accent bar (active only)
                if (isActive) {
                    g2.setColor(ACCENT);
                    g2.fillRoundRect(0, 4, 4, getHeight()-8, 4, 4);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.putClientProperty("active", active);
        l.putClientProperty("navKey", key);
        l.setFont(new Font(UI_FONT, active ? Font.BOLD : Font.PLAIN, 12));
        l.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 18));
        l.setMaximumSize(new Dimension(180, 42));
        l.setAlignmentX(LEFT_ALIGNMENT);
        l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l.putClientProperty("role","nav");
        allLabels.add(l);
        navHoverT.put(l, 0f);

        l.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                String k = (String) l.getClientProperty("navKey");
                if ("THEME".equals(k))  { toggleTheme();  return; }
                if ("EXPORT".equals(k)) { exportHistory(); return; }
                switchNav(k);
            }
            public void mouseEntered(MouseEvent e) { navHoverT.put(l, 0.01f); }
            public void mouseExited (MouseEvent e) {
                if (!Boolean.TRUE.equals(l.getClientProperty("active"))) navHoverT.put(l, 0f);
            }
        });
        return l;
    }

    private void startNavHoverTimer() {
        navHoverTimer = new Timer(16, e -> {
            boolean dirty = false;
            for (JLabel lbl : navHoverT.keySet()) {
                if (lbl == null) continue;
                boolean active  = Boolean.TRUE.equals(lbl.getClientProperty("active"));
                float   cur     = navHoverT.get(lbl);
                boolean hovered = lbl.getMousePosition() != null;
                float   target  = (hovered || active) ? 1f : 0f;
                float   speed   = 0.12f;
                float   next    = cur + (target - cur) * speed;
                if (Math.abs(next - cur) > 0.003f) {
                    navHoverT.put(lbl, next);
                    lbl.repaint();
                    dirty = true;
                }
            }
        });
        navHoverTimer.start();
    }

    private void setNavActive(JLabel l, boolean active) {
        l.putClientProperty("active", active);
        l.setFont(new Font(UI_FONT, active ? Font.BOLD : Font.PLAIN, 12));
        l.setForeground(active ? TXT_PRI : TXT_SEC);
        if (active) navHoverT.put(l, 1f); else navHoverT.put(l, 0f);
        l.repaint();
    }

    private void switchNav(String key) {
        activeNav = key;
        setNavActive(navArith,   "ARITH".equals(key));
        setNavActive(navConv,    "CONV".equals(key));
        setNavActive(navHistory, "HISTORY".equals(key));
        cardLayout.show(mainCards, key);
        updateBreadcrumb(key);
        // Animate the visible panel in
        for (Component c : mainCards.getComponents())
            if (c.isVisible()) { animateCardIn(c); break; }
    }

    // ── Card slide+fade in ────────────────────────────────
    private void animateCardIn(Component target) {
        if (!(target instanceof JPanel)) return;
        slideTarget = (JPanel) target;
        cardSlideT  = 0f;
        cardAlphaT  = 0f;
        if (cardSlideTimer != null) cardSlideTimer.stop();
        cardSlideTimer = new Timer(12, e -> {
            cardSlideT += 0.07f;
            cardAlphaT += 0.07f;
            if (cardSlideT >= 1f) { cardSlideT = 1f; cardAlphaT = 1f; ((Timer)e.getSource()).stop(); }
            if (slideTarget != null) slideTarget.repaint();
        });
        cardSlideTimer.start();
    }

    // ── Top Bar ───────────────────────────────────────────
    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setPreferredSize(new Dimension(0, 44));
        bar.putClientProperty("role","topbar");
        allPanels.add(bar);
        bar.setBorder(BorderFactory.createEmptyBorder(0,20,0,20));

        breadcrumb = new JLabel("charmy  /  arithmetic engine");
        breadcrumb.setFont(new Font(UI_FONT, Font.PLAIN, 12));
        breadcrumb.putClientProperty("role","sec"); allLabels.add(breadcrumb);
        bar.add(breadcrumb, BorderLayout.WEST);

        JLabel sc = new JLabel("Alt+A  ·  Alt+C  ·  Alt+E");
        sc.setFont(new Font(UI_FONT, Font.PLAIN, 10));
        sc.putClientProperty("role","muted"); allLabels.add(sc);
        bar.add(sc, BorderLayout.EAST);
        return bar;
    }

    private void updateBreadcrumb(String key) {
        String name = switch(key) {
            case "CONV"    -> "conversion engine";
            case "HISTORY" -> "history";
            default        -> "arithmetic engine";
        };
        breadcrumb.setText("charmy  /  " + name);
    }

    // ── Content ───────────────────────────────────────────
    private JPanel buildContent() {
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.putClientProperty("role","bg"); allPanels.add(wrap);
        wrap.setBorder(BorderFactory.createEmptyBorder(16,16,10,16));
        mainCards = new JPanel(cardLayout);
        mainCards.setOpaque(false);
        mainCards.add(buildArithView(),   "ARITH");
        mainCards.add(buildConvView(),    "CONV");
        mainCards.add(buildHistoryView(), "HISTORY");
        wrap.add(mainCards, BorderLayout.CENTER);
        return wrap;
    }

    // ── Arithmetic View ───────────────────────────────────
    private JPanel buildArithView() {
        JPanel row = new JPanel(new GridLayout(1,2,16,0));
        row.setOpaque(false);
        row.add(buildInputCard());
        row.add(buildResultCard());
        return row;
    }

    private JPanel buildInputCard() {
        JPanel card = makeCard();
        card.setLayout(new GridBagLayout());
        GridBagConstraints gc = defaultGbc();

        gc.gridx=0; gc.gridy=0; gc.gridwidth=2;
        card.add(makeSectionLbl("INPUT"), gc);

        gc.gridy=1; card.add(makeFieldLbl("NUMBER 1"), gc);
        gc.gridy=2; card.add(buildFieldComboRow(in1, b1, validIn1), gc);
        gc.gridy=3; card.add(makeFieldLbl("OPERATION"), gc);
        gc.gridy=4; card.add(buildOpButtons(), gc);
        gc.gridy=5; card.add(makeFieldLbl("NUMBER 2"), gc);
        gc.gridy=6; card.add(buildFieldComboRow(in2, b2, validIn2), gc);
        gc.gridy=7; card.add(makeFieldLbl("RESULT BASE"), gc);
        gc.gridy=8; card.add(buildComboRow(rBase), gc);

        gc.gridy=9; gc.weighty=1; gc.fill=GridBagConstraints.VERTICAL;
        card.add(Box.createVerticalGlue(), gc);
        gc.weighty=0; gc.fill=GridBagConstraints.HORIZONTAL;

        gc.gridy=10;
        calcBtn = makeCalcBtn("Calculate  →");
        card.add(calcBtn, gc);
        calcBtn.addActionListener(e -> {
            fireRipple(calcBtn);
            doArithmetic();
        });
        in1.addActionListener(e -> doArithmetic());
        in2.addActionListener(e -> doArithmetic());

        gc.gridy=11; card.add(buildTipsRow(), gc);
        return card;
    }

    private JPanel buildFieldComboRow(JTextField field, JComboBox<String> combo, JLabel valid) {
        JPanel wrap = new JPanel(new BorderLayout(0,2)); wrap.setOpaque(false);
        JPanel row  = new JPanel(new BorderLayout(6,0)); row.setOpaque(false);
        styleField(field);
        field.setPreferredSize(new Dimension(0,36));
        styleCombo(combo);
        combo.setPreferredSize(new Dimension(88,36));
        combo.setMaximumSize(new Dimension(88,36));
        row.add(field, BorderLayout.CENTER);
        row.add(combo, BorderLayout.EAST);
        valid.setFont(new Font(UI_FONT, Font.PLAIN, 10));
        valid.putClientProperty("role","valid"); allLabels.add(valid);
        wrap.add(row,   BorderLayout.CENTER);
        wrap.add(valid, BorderLayout.SOUTH);
        return wrap;
    }

    private JPanel buildComboRow(JComboBox<String> combo) {
        JPanel wrap = new JPanel(new BorderLayout()); wrap.setOpaque(false);
        styleCombo(combo);
        combo.setPreferredSize(new Dimension(0,36));
        wrap.add(combo, BorderLayout.CENTER);
        return wrap;
    }

    private JPanel buildOpButtons() {
        String[] syms    = {"+","−","×","÷"};
        String[] opCodes = {"+","-","*","/"};
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        row.setOpaque(false);
        for (int i=0; i<4; i++) {
            final String sym = syms[i];
            final String code= opCodes[i];
            final int idx = i;
            JButton b = new JButton(sym) {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    boolean active = code.equals(selectedOp);
                    float sc = opScale[idx];
                    int w = getWidth(), h = getHeight();
                    // Apply spring scale from center
                    g2.translate(w/2.0, h/2.0);
                    g2.scale(sc, sc);
                    g2.translate(-w/2.0, -h/2.0);
                    g2.setColor(active ? ACCENT : OP_INACTIVE);
                    g2.fillRoundRect(0,0,w,h,10,10);
                    if (!active) { g2.setColor(OP_BORDER); g2.drawRoundRect(0,0,w-1,h-1,10,10); }
                    g2.setColor(active ? Color.WHITE : TXT_SEC);
                    g2.setFont(getFont());
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(sym,(w-fm.stringWidth(sym))/2,(h+fm.getAscent()-fm.getDescent())/2);
                    g2.dispose();
                }
            };
            b.setFont(new Font(UI_FONT, Font.BOLD, 17));
            b.setForeground(Color.WHITE);
            b.setOpaque(false); b.setContentAreaFilled(false);
            b.setBorderPainted(false); b.setFocusPainted(false);
            b.setPreferredSize(new Dimension(50, 44));
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.addActionListener(e -> {
                selectedOp = code;
                springOpButton(idx);
            });
            opBtns[i] = b;
            row.add(b);
        }
        return row;
    }

    // Spring-bounce a single op button
    private void springOpButton(int idx) {
        opScale[idx] = 0.82f;
        Timer t = new Timer(14, null);
        t.addActionListener(e -> {
            opScale[idx] += (1f - opScale[idx]) * 0.28f;
            if (Math.abs(opScale[idx]-1f) < 0.005f) { opScale[idx]=1f; t.stop(); }
            for (JButton b : opBtns) if (b!=null) b.repaint();
        });
        t.start();
    }

    // ── Ripple on calc button ─────────────────────────────
    private void fireRipple(JButton btn) {
        rippleCx     = btn.getWidth()/2;
        rippleCy     = btn.getHeight()/2;
        rippleRadius = 0f;
        rippleAlpha  = 0.55f;
        if (rippleHost == null) return;
        Timer rt = new Timer(14, null);
        float maxR = (float)Math.sqrt(btn.getWidth()*btn.getWidth()+btn.getHeight()*btn.getHeight());
        rt.addActionListener(e -> {
            rippleRadius += maxR * 0.07f;
            rippleAlpha  -= 0.035f;
            if (rippleAlpha<=0) { rippleAlpha=0; rt.stop(); }
            btn.repaint();
        });
        rt.start();
    }

    private JPanel buildResultCard() {
        JPanel card = makeCard();
        card.setLayout(new BorderLayout(0,10));
        card.add(makeSectionLbl("RESULT"), BorderLayout.NORTH);
        rippleHost = card;

        JPanel display = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                // Animated corner brackets
                float eased = easeOutCubic(Math.min(1f, cardAlphaT));
                int m=12, L=(int)(18*eased);
                g2.setColor(CARD_BORDER);
                g2.setStroke(new BasicStroke(1.5f));
                if (L>0) {
                    g2.drawLine(m,m,m+L,m); g2.drawLine(m,m,m,m+L);
                    g2.drawLine(getWidth()-m,m,getWidth()-m-L,m); g2.drawLine(getWidth()-m,m,getWidth()-m,m+L);
                    g2.drawLine(m,getHeight()-m,m+L,getHeight()-m); g2.drawLine(m,getHeight()-m,m,getHeight()-m-L);
                    g2.drawLine(getWidth()-m,getHeight()-m,getWidth()-m-L,getHeight()-m);
                    g2.drawLine(getWidth()-m,getHeight()-m,getWidth()-m,getHeight()-m-L);
                }
                g2.dispose();
            }
        };
        display.putClientProperty("role","resbg"); allPanels.add(display);
        display.setBorder(BorderFactory.createLineBorder(CARD_BORDER));

        JPanel inner = new JPanel();
        inner.setOpaque(false);
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));

        outArith.setText(" ");
        outArith.setFont(new Font(MONO_FONT, Font.BOLD, 56));
        outArith.setAlignmentX(CENTER_ALIGNMENT);
        outArith.setHorizontalAlignment(SwingConstants.CENTER);
        outArith.putClientProperty("role","result"); allLabels.add(outArith);

        exprLabel.setFont(new Font(UI_FONT, Font.PLAIN, 11));
        exprLabel.setAlignmentX(CENTER_ALIGNMENT);
        exprLabel.setHorizontalAlignment(SwingConstants.CENTER);
        exprLabel.putClientProperty("role","muted"); allLabels.add(exprLabel);

        inner.add(Box.createVerticalGlue());
        inner.add(outArith);
        inner.add(Box.createVerticalStrut(6));
        inner.add(exprLabel);
        inner.add(Box.createVerticalGlue());
        display.add(inner);
        card.add(display, BorderLayout.CENTER);

        // Calc button with ripple
        calcBtn = makeCalcBtn("Calculate  →");
        card.add(calcBtn, BorderLayout.SOUTH);
        // (listener attached in buildInputCard; re-set here for copy button)
        JButton copyBtn = makeSecBtn("Copy to clipboard");
        // We need both calc and copy, so put them in a panel
        JPanel btnRow = new JPanel(new GridLayout(1,2,8,0));
        btnRow.setOpaque(false);
        btnRow.add(calcBtn);
        btnRow.add(copyBtn);
        card.remove(calcBtn);
        card.add(btnRow, BorderLayout.SOUTH);
        calcBtn.addActionListener(e -> { fireRipple(calcBtn); doArithmetic(); });
        copyBtn.addActionListener(e -> copyClip(outArith.getText(), "Result copied!"));

        return card;
    }

    // ── Conversion View ───────────────────────────────────
    private JPanel buildConvView() {
        JPanel row = new JPanel(new GridLayout(1,2,16,0)); row.setOpaque(false);

        JPanel ic = makeCard();
        ic.setLayout(new GridBagLayout());
        GridBagConstraints gc = defaultGbc();
        gc.gridx=0; gc.gridy=0; gc.gridwidth=2;
        ic.add(makeSectionLbl("CONVERT"),gc);
        gc.gridy=1; ic.add(makeFieldLbl("NUMBER"),gc);
        gc.gridy=2; ic.add(buildFieldComboRow(convIn,fb,validConv),gc);
        gc.gridy=3; ic.add(makeFieldLbl("TO BASE"),gc);
        gc.gridy=4; ic.add(buildComboRow(tb),gc);
        gc.gridy=5; gc.weighty=1; gc.fill=GridBagConstraints.VERTICAL;
        ic.add(Box.createVerticalGlue(),gc);
        gc.weighty=0; gc.fill=GridBagConstraints.HORIZONTAL;
        gc.gridy=6;
        convBtn = makeCalcBtn("Convert  →");
        ic.add(convBtn,gc);
        convBtn.addActionListener(e -> { fireRipple(convBtn); doConversion(); });
        convIn.addActionListener(e -> doConversion());

        JPanel rc = makeCard();
        rc.setLayout(new BorderLayout(0,10));
        rc.add(makeSectionLbl("RESULT"), BorderLayout.NORTH);

        JPanel disp = new JPanel(new GridBagLayout());
        disp.putClientProperty("role","resbg"); allPanels.add(disp);
        disp.setBorder(BorderFactory.createLineBorder(CARD_BORDER));

        outConv.setText(" ");
        outConv.setFont(new Font(MONO_FONT, Font.BOLD, 56));
        outConv.setHorizontalAlignment(SwingConstants.CENTER);
        outConv.putClientProperty("role","result"); allLabels.add(outConv);
        disp.add(outConv);
        rc.add(disp, BorderLayout.CENTER);

        JButton copyBtn = makeSecBtn("Copy to clipboard");
        rc.add(copyBtn, BorderLayout.SOUTH);
        copyBtn.addActionListener(e -> copyClip(outConv.getText(), "Conversion copied!"));

        row.add(ic); row.add(rc);
        return row;
    }

    // ── History View ──────────────────────────────────────
    private JPanel buildHistoryView() {
        JPanel card = makeCard();
        card.setLayout(new BorderLayout(0,10));

        JPanel hdr = new JPanel(new BorderLayout()); hdr.setOpaque(false);
        hdr.add(makeSectionLbl("CALCULATION HISTORY"), BorderLayout.WEST);
        JButton clr = makeSecBtn("✕  Clear");
        clr.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(this,"Clear all history?","Confirm",
                JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION) history.clear();
        });
        hdr.add(clr, BorderLayout.EAST);
        card.add(hdr, BorderLayout.NORTH);

        JList<String> list = new JList<>(history.getModel());
        list.setFont(new Font(MONO_FONT, Font.PLAIN, 12));
        list.setBorder(BorderFactory.createEmptyBorder(8,12,8,12));

        JScrollPane sp = new JScrollPane(list);
        sp.putClientProperty("histlist", list);
        sp.putClientProperty("role","resbg");
        allPanels.add(sp);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    // ── Status Bar ────────────────────────────────────────
    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT,16,4));
        bar.setPreferredSize(new Dimension(0,28));
        bar.putClientProperty("role","topbar"); allPanels.add(bar);
        statusBar = new JLabel("BIN 0,1  ·  OCT 0-7  ·  DEC 0-9  ·  HEX 0-9, A-F");
        statusBar.setFont(new Font(UI_FONT, Font.PLAIN, 10));
        statusBar.putClientProperty("role","muted"); allLabels.add(statusBar);
        bar.add(statusBar);
        return bar;
    }

    // ── Widget factories ──────────────────────────────────
    private JPanel makeCard() {
        JPanel p = new JPanel();
        p.putClientProperty("role","card");
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(CARD_BORDER,1),
            BorderFactory.createEmptyBorder(16,16,16,16)));
        allPanels.add(p);
        return p;
    }

    private JLabel makeSectionLbl(String text) {
        JLabel l = new JLabel(text);
        l.setFont(new Font(UI_FONT, Font.BOLD, 9));
        l.setBorder(BorderFactory.createEmptyBorder(0,0,6,0));
        l.putClientProperty("role","muted"); allLabels.add(l);
        return l;
    }

    private JLabel makeFieldLbl(String text) {
        JLabel l = new JLabel(text);
        l.setFont(new Font(UI_FONT, Font.PLAIN, 10));
        l.setBorder(BorderFactory.createEmptyBorder(6,0,3,0));
        l.putClientProperty("role","sec"); allLabels.add(l);
        return l;
    }

    private void styleField(JTextField f) {
        f.setFont(new Font(MONO_FONT, Font.BOLD, 14));
        f.setBackground(INP_BG); f.setForeground(TXT_PRI); f.setCaretColor(ACCENT);
        f.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(INP_BORDER,1),
            BorderFactory.createEmptyBorder(7,10,7,10)));
        f.putClientProperty("role","field"); allFields.add(f);
    }

    private void styleCombo(JComboBox<String> c) {
        c.setBackground(INP_BG); c.setForeground(TXT_PRI);
        c.setFont(new Font(UI_FONT, Font.PLAIN, 13));
        c.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(
                    JList<?> lst, Object val, int idx, boolean sel, boolean foc) {
                JLabel l = (JLabel)super.getListCellRendererComponent(lst,val,idx,sel,foc);
                l.setBackground(sel ? ACCENT_DIM : INP_BG);
                l.setForeground(TXT_PRI);
                l.setBorder(BorderFactory.createEmptyBorder(4,10,4,10));
                l.setFont(new Font(UI_FONT, Font.PLAIN, 13));
                return l;
            }
        });
        c.setUI(new BasicComboBoxUI() {
            @Override protected JButton createArrowButton() {
                JButton b = new JButton("▾") {
                    @Override protected void paintComponent(Graphics g) {
                        Graphics2D g2 = (Graphics2D)g.create();
                        g2.setColor(INP_BG); g2.fillRect(0,0,getWidth(),getHeight());
                        g2.setColor(TXT_SEC);
                        g2.setFont(new Font(UI_FONT,Font.PLAIN,11));
                        FontMetrics fm=g2.getFontMetrics(); String s="▾";
                        g2.drawString(s,(getWidth()-fm.stringWidth(s))/2,(getHeight()+fm.getAscent()-fm.getDescent())/2);
                        g2.dispose();
                    }
                };
                b.setBorder(BorderFactory.createEmptyBorder()); b.setOpaque(false); return b;
            }
            @Override protected ComboPopup createPopup() {
                BasicComboPopup p = new BasicComboPopup(comboBox) {
                    @Override protected void configurePopup() {
                        super.configurePopup();
                        setBorder(BorderFactory.createLineBorder(INP_BORDER));
                    }
                };
                p.getList().setBackground(INP_BG); p.getList().setForeground(TXT_PRI); return p;
            }
            @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
                g.setColor(INP_BG); g.fillRect(bounds.x,bounds.y,bounds.width,bounds.height);
            }
        });
        c.setBorder(BorderFactory.createLineBorder(INP_BORDER,1));
        c.putClientProperty("role","combo"); allCombos.add(c);
    }

    private JButton makeCalcBtn(String text) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D)g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(ACCENT);
                g2.fillRoundRect(0,0,getWidth(),getHeight(),10,10);
                // Draw ripple if this is the ripple host
                if (rippleAlpha > 0 && rippleHost != null) {
                    g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, rippleAlpha));
                    g2.setColor(Color.WHITE);
                    int r = (int)rippleRadius;
                    g2.fillOval(rippleCx-r, rippleCy-r, r*2, r*2);
                    g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,1f));
                }
                g2.setColor(Color.WHITE);
                g2.setFont(getFont());
                FontMetrics fm=g2.getFontMetrics();
                g2.drawString(getText(),(getWidth()-fm.stringWidth(getText()))/2,
                    (getHeight()+fm.getAscent()-fm.getDescent())/2);
                g2.dispose();
            }
        };
        b.setFont(new Font(UI_FONT, Font.BOLD, 13));
        b.setForeground(Color.WHITE);
        b.setOpaque(false); b.setContentAreaFilled(false);
        b.setBorderPainted(false); b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(12,0,12,0));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private JButton makeSecBtn(String text) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2=(Graphics2D)g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(OP_INACTIVE); g2.fillRoundRect(0,0,getWidth(),getHeight(),10,10);
                g2.setColor(OP_BORDER);   g2.drawRoundRect(0,0,getWidth()-1,getHeight()-1,10,10);
                g2.dispose(); super.paintComponent(g);
            }
        };
        b.setFont(new Font(UI_FONT, Font.PLAIN, 12));
        b.setForeground(TXT_PRI);
        b.setOpaque(false); b.setContentAreaFilled(false);
        b.setBorderPainted(false); b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(10,18,10,18));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty("role","secbtn");
        return b;
    }

    private JPanel buildTipsRow() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT,10,0)); p.setOpaque(false);
        for (String t : new String[]{"BIN 0,1","OCT 0–7","DEC 0–9","HEX 0–9, A–F"}) {
            JLabel l = new JLabel(t);
            l.setFont(new Font(UI_FONT, Font.PLAIN, 10));
            l.putClientProperty("role","muted"); allLabels.add(l); p.add(l);
        }
        return p;
    }

    private GridBagConstraints defaultGbc() {
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets  = new Insets(2,0,2,0);
        gc.fill    = GridBagConstraints.HORIZONTAL;
        gc.weightx = 1;
        gc.anchor  = GridBagConstraints.NORTHWEST;
        return gc;
    }

    private JPanel trackPanel(JPanel p) { allPanels.add(p); return p; }
    private JScrollPane trackScroll(JScrollPane sp) { allPanels.add(sp); return sp; }

    // =====================================================
    // Theme Engine — smooth cross-fade
    // =====================================================
    private void toggleTheme() {
        isDark = !isDark;
        // Capture current colors as "from"
        Color fromBG=BG, fromSB=SIDEBAR_BG, fromSS=SIDEBAR_SEL, fromCB=CARD_BG, fromCBD=CARD_BORDER,
              fromA=ACCENT, fromAD=ACCENT_DIM, fromTP=TXT_PRI, fromTS=TXT_SEC, fromTM=TXT_MUTED,
              fromIB=INP_BG, fromIBD=INP_BORDER, fromRB=RES_BG, fromG=GREEN, fromR=RED,
              fromOI=OP_INACTIVE, fromOB=OP_BORDER;
        // Load target
        if (isDark) loadDarkIntoTarget(); else loadLightIntoTarget();

        if (themeFadeTimer != null) themeFadeTimer.stop();
        themeFadeT = 0f;
        final int STEPS = 24;
        themeFadeTimer = new Timer(14, null);
        themeFadeTimer.addActionListener(e -> {
            themeFadeT += 1f/STEPS;
            if (themeFadeT >= 1f) { themeFadeT=1f; ((Timer)e.getSource()).stop(); snapCurrentToTarget(); }
            float et = easeOutCubic(themeFadeT);
            BG=lerp(fromBG,tBG,et); SIDEBAR_BG=lerp(fromSB,tSIDEBAR_BG,et);
            SIDEBAR_SEL=lerp(fromSS,tSIDEBAR_SEL,et); CARD_BG=lerp(fromCB,tCARD_BG,et);
            CARD_BORDER=lerp(fromCBD,tCARD_BORDER,et); ACCENT=lerp(fromA,tACCENT,et);
            ACCENT_DIM=lerp(fromAD,tACCENT_DIM,et); TXT_PRI=lerp(fromTP,tTXT_PRI,et);
            TXT_SEC=lerp(fromTS,tTXT_SEC,et); TXT_MUTED=lerp(fromTM,tTXT_MUTED,et);
            INP_BG=lerp(fromIB,tINP_BG,et); INP_BORDER=lerp(fromIBD,tINP_BORDER,et);
            RES_BG=lerp(fromRB,tRES_BG,et); GREEN=lerp(fromG,tGREEN,et); RED=lerp(fromR,tRED,et);
            OP_INACTIVE=lerp(fromOI,tOP_INACTIVE,et); OP_BORDER=lerp(fromOB,tOP_BORDER,et);
            applyTheme();
        });
        themeFadeTimer.start();
        setStatus("Switched to " + (isDark ? "dark" : "light") + " mode.", TXT_SEC);
    }

    private void applyTheme() {
        for (JComponent comp : allPanels) {
            String role = (String)comp.getClientProperty("role");
            if (role == null) role = "";
            switch (role) {
                case "sidebar" -> { comp.setBackground(SIDEBAR_BG); ((JComponent)comp).setBorder(BorderFactory.createMatteBorder(0,0,0,1,CARD_BORDER)); }
                case "card"    -> { comp.setBackground(CARD_BG); ((JComponent)comp).setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(CARD_BORDER,1),BorderFactory.createEmptyBorder(16,16,16,16))); }
                case "resbg"   -> { comp.setBackground(RES_BG); ((JComponent)comp).setBorder(BorderFactory.createLineBorder(CARD_BORDER)); }
                case "topbar"  -> { comp.setBackground(BG); ((JComponent)comp).setBorder(BorderFactory.createMatteBorder(0,0,1,0,CARD_BORDER)); }
                case "divider" -> {}  // custom paint handles it
                default        -> comp.setBackground(BG);
            }
            if (comp instanceof JScrollPane sp) {
                sp.setBorder(BorderFactory.createLineBorder(CARD_BORDER));
                sp.getViewport().setBackground(INP_BG);
                JList<?> list = (JList<?>)sp.getClientProperty("histlist");
                if (list != null) {
                    list.setBackground(INP_BG); list.setForeground(TXT_PRI);
                    list.setSelectionBackground(ACCENT_DIM); list.setSelectionForeground(TXT_PRI);
                }
            }
            comp.repaint();
        }
        for (JLabel l : allLabels) {
            String role = (String)l.getClientProperty("role");
            if (role==null) role="";
            switch (role) {
                case "muted"   -> l.setForeground(TXT_MUTED);
                case "sec"     -> l.setForeground(TXT_SEC);
                case "appname" -> l.setForeground(TXT_PRI);
                case "nav"     -> l.setForeground(Boolean.TRUE.equals(l.getClientProperty("active")) ? TXT_PRI : TXT_SEC);
                case "result"  -> l.setForeground(GREEN);
                case "valid"   -> {}
                default        -> l.setForeground(TXT_PRI);
            }
            l.repaint();
        }
        for (JTextField f : allFields) {
            f.setBackground(INP_BG); f.setForeground(TXT_PRI); f.setCaretColor(ACCENT);
            f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(INP_BORDER,1),BorderFactory.createEmptyBorder(7,10,7,10)));
            f.repaint();
        }
        for (JComboBox<String> c : allCombos) {
            c.setBackground(INP_BG); c.setForeground(TXT_PRI);
            c.setBorder(BorderFactory.createLineBorder(INP_BORDER,1)); c.repaint();
        }
        for (JButton b : opBtns) if (b!=null) b.repaint();
        repaint();
    }

    // =====================================================
    // Result counter animation (number ticker)
    // =====================================================
    private void animateResult(String target, boolean isArith) {
        if (counterTimer != null) counterTimer.stop();
        counterTarget   = target;
        counterIsArith  = isArith;
        counterCurrent  = "";
        counterStep     = 0;
        counterTotal    = target.length();
        JLabel lbl      = isArith ? outArith : outConv;

        counterTimer = new Timer(28, null);
        counterTimer.addActionListener(e -> {
            counterStep++;
            // Reveal characters left-to-right with a random "scanning" suffix
            int revealed = (int)((float)counterStep / counterTotal * counterTotal);
            revealed = Math.min(revealed + 1, counterTotal);
            String prefix = counterTarget.substring(0, revealed);
            String suffix = counterStep < counterTotal
                ? scramble(counterTotal - revealed)
                : "";
            lbl.setText(prefix + suffix);
            if (counterStep >= counterTotal) {
                lbl.setText(counterTarget);
                ((Timer)e.getSource()).stop();
            }
        });
        counterTimer.start();
    }

    private static final char[] SCAN_CHARS = "0123456789ABCDEF?!@#".toCharArray();
    private String scramble(int len) {
        StringBuilder sb = new StringBuilder();
        for (int i=0; i<Math.min(len,4); i++)
            sb.append(SCAN_CHARS[(int)(Math.random()*SCAN_CHARS.length)]);
        return sb.toString();
    }

    // =====================================================
    // Business Logic
    // =====================================================
    private void doArithmetic() {
        String s1=in1.getText().trim().toUpperCase(), s2=in2.getText().trim().toUpperCase();
        if (s1.isEmpty()||s2.isEmpty()) { setStatus("Fill in both number fields.", RED); return; }
        try {
            int base1=Integer.parseInt((String)b1.getSelectedItem());
            int base2=Integer.parseInt((String)b2.getSelectedItem());
            int outB =Integer.parseInt((String)rBase.getSelectedItem());
            String res = converter.performArithmetic(s1,s2,base1,base2,selectedOp,outB);
            outArith.setForeground(GREEN);
            animateResult(res, true);
            String sym = switch(selectedOp){ case "-"->"−"; case "*"->"×"; case "/"->"÷"; default->"+"; };
            exprLabel.setText(s1+"  "+sym+"  "+s2+"  →  base "+outB);
            history.add("["+now()+"]  "+s1+" "+sym+" "+s2+" = "+res);
            setStatus("Calculation complete.", GREEN);
        } catch (ArithmeticException ex) {
            outArith.setForeground(RED); outArith.setText("÷ 0");
            exprLabel.setText("Division by zero");
            setStatus("Error: division by zero.", RED);
        } catch (NumberFormatException ex) {
            outArith.setForeground(RED); outArith.setText("ERR");
            exprLabel.setText("Invalid digit for base");
            setStatus("Error: invalid digit.", RED);
        }
    }

    private void doConversion() {
        String s=convIn.getText().trim().toUpperCase();
        if (s.isEmpty()) { setStatus("Enter a number.", RED); return; }
        try {
            int from=Integer.parseInt((String)fb.getSelectedItem());
            int to  =Integer.parseInt((String)tb.getSelectedItem());
            long dec=converter.convertToDecimal(s, from);
            String res=converter.convertFromDecimal(dec, to);
            outConv.setForeground(GREEN);
            animateResult(res, false);
            history.add("["+now()+"]  "+s+" (b"+from+") → "+res+" (b"+to+")");
            setStatus("Conversion complete.", GREEN);
        } catch (NumberFormatException ex) {
            outConv.setForeground(RED); outConv.setText("ERR");
            setStatus("Error: invalid digit.", RED);
        }
    }

    // =====================================================
    // Live Validation
    // =====================================================
    private void setupLiveValidation() {
        addDocListener(in1,    ()-> validate(in1,    (String)b1.getSelectedItem(), validIn1));
        addDocListener(in2,    ()-> validate(in2,    (String)b2.getSelectedItem(), validIn2));
        addDocListener(convIn, ()-> validate(convIn, (String)fb.getSelectedItem(), validConv));
    }

    private void addDocListener(JTextField f, Runnable r) {
        f.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e){ r.run(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e){ r.run(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e){ r.run(); }
        });
    }

    private void validate(JTextField f, String base, JLabel lbl) {
        String t=f.getText().trim().toUpperCase();
        if (t.isEmpty()) { lbl.setText(" "); resetFieldBorder(f); return; }
        try {
            Long.parseLong(t, Integer.parseInt(base));
            lbl.setText("✓  valid"); lbl.setForeground(GREEN);
            f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GREEN,1),BorderFactory.createEmptyBorder(7,10,7,10)));
        } catch (NumberFormatException ex) {
            lbl.setText("✗  invalid"); lbl.setForeground(RED);
            f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(RED,1),BorderFactory.createEmptyBorder(7,10,7,10)));
        }
    }

    private void resetFieldBorder(JTextField f) {
        f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(INP_BORDER,1),BorderFactory.createEmptyBorder(7,10,7,10)));
    }

    // =====================================================
    // Keyboard shortcuts
    // =====================================================
    private void setupKeyboardShortcuts() {
        bind(KeyEvent.VK_A, InputEvent.ALT_DOWN_MASK, "arith",  ()-> switchNav("ARITH"));
        bind(KeyEvent.VK_C, InputEvent.ALT_DOWN_MASK, "conv",   ()-> switchNav("CONV"));
        bind(KeyEvent.VK_E, InputEvent.ALT_DOWN_MASK, "export", this::exportHistory);
    }

    private void bind(int key, int mod, String name, Runnable r) {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
            .put(KeyStroke.getKeyStroke(key,mod), name);
        getRootPane().getActionMap().put(name,
            new AbstractAction(){ public void actionPerformed(ActionEvent e){ r.run(); }});
    }

    // =====================================================
    // Export / Clipboard / Status
    // =====================================================
    private void exportHistory() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("history_export.txt"));
        if (fc.showSaveDialog(this)==JFileChooser.APPROVE_OPTION) {
            try (PrintWriter pw=new PrintWriter(new FileWriter(fc.getSelectedFile()))) {
                for (int i=0; i<history.getModel().getSize(); i++) pw.println(history.getModel().get(i));
                setStatus("Exported  →  "+fc.getSelectedFile().getName(), GREEN);
            } catch (Exception ex) { setStatus("Export failed.", RED); }
        }
    }

    private void copyClip(String text, String msg) {
        if (text==null||text.isBlank()) { setStatus("Nothing to copy.", TXT_SEC); return; }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text.trim()),null);
        setStatus("✓  "+msg, GREEN);
    }

    private void setStatus(String msg, Color col) {
        statusBar.setText(msg); statusBar.setForeground(col);
        new Timer(3500, e -> {
            statusBar.setText("BIN 0,1  ·  OCT 0-7  ·  DEC 0-9  ·  HEX 0-9, A-F");
            statusBar.setForeground(TXT_MUTED);
            ((Timer)e.getSource()).stop();
        }).start();
    }

    private String now() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    }

    // =====================================================
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) {}
        SwingUtilities.invokeLater(BaseCalculatorDashboard::new);
    }
}