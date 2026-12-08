package com.max.calculator;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Random;

public class MainActivity extends Activity {

    private static final int PORT = 45678;

    private static final int COLOR_BG = 0xFF0B0F17;
    private static final int COLOR_SURFACE = 0xFF141B26;
    private static final int COLOR_CARD = 0xFF1E293B;
    private static final int COLOR_PRIMARY = 0xFF2563EB;
    private static final int COLOR_PURPLE = 0xFF7C3AED;
    private static final int COLOR_GREEN = 0xFF16A34A;
    private static final int COLOR_RED = 0xFFEF4444;
    private static final int COLOR_BLUE_O = 0xFF38BDF8;
    private static final int COLOR_TEXT = 0xFFF1F5F9;
    private static final int COLOR_MUTED = 0xFF94A3B8;
    private static final int COLOR_BORDER = 0xFF334155;

    private final String[] board = new String[9];
    private final Button[] cellButtons = new Button[9];
    private final Random random = new Random();

    // mode: "BOT" أو "HOTSPOT"
    private String gameMode = "BOT";
    private boolean connected = false;
    private String mySymbol = "X";
    private String botSymbol = "O";
    private String currentTurn = "X";
    private boolean gameOver = false;

    private int scoreX = 0;
    private int scoreO = 0;

    private TextView tvStatus;
    private TextView tvScore;
    private LinearLayout hotspotBox;
    private EditText etHostIp;
    private Button btnModeBot;
    private Button btnModeHotspot;

    private ServerSocket serverSocket;
    private Socket socket;
    private PrintWriter outWriter;

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            getWindow().setStatusBarColor(COLOR_BG);
            getWindow().setNavigationBarColor(COLOR_BG);
        } catch (Exception ignored) {
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COLOR_BG);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);
        root.setPadding(dp(12), dp(14), dp(12), dp(24));
        scroll.addView(root);

        // بطاقة العنوان والـ IP
        LinearLayout topCard = makeCard(COLOR_SURFACE, 16);
        topCard.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("لعبة O - X (ضد روبوت أو نقطة اتصال)");
        tvTitle.setTextColor(COLOR_TEXT);
        tvTitle.setTextSize(18);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        topCard.addView(tvTitle);

        TextView tvLocalIp = new TextView(this);
        tvLocalIp.setText("IP جهازك: " + getLocalIpAddress());
        tvLocalIp.setTextColor(COLOR_MUTED);
        tvLocalIp.setTextSize(12);
        LinearLayout.LayoutParams ipLp = new LinearLayout.LayoutParams(-1, -2);
        ipLp.topMargin = dp(4);
        topCard.addView(tvLocalIp, ipLp);

        root.addView(topCard, new LinearLayout.LayoutParams(-1, -2));

        // اختيار نمط اللعب: روبوت أو نقطة اتصال
        LinearLayout modeCard = makeCard(COLOR_SURFACE, 16);
        modeCard.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams modeLp = new LinearLayout.LayoutParams(-1, -2);
        modeLp.topMargin = dp(10);
        root.addView(modeCard, modeLp);

        LinearLayout switchRow = new LinearLayout(this);
        switchRow.setOrientation(LinearLayout.HORIZONTAL);

        btnModeBot = makeButton("ضد الروبوت", COLOR_PURPLE);
        btnModeBot.setTextSize(13);
        btnModeBot.setPadding(0, dp(10), 0, dp(10));
        btnModeBot.setOnClickListener(v -> selectBotMode());
        LinearLayout.LayoutParams mbLp = new LinearLayout.LayoutParams(0, -2, 1f);
        mbLp.rightMargin = dp(6);
        switchRow.addView(btnModeBot, mbLp);

        btnModeHotspot = makeButton("عبر نقطة الاتصال", COLOR_CARD);
        btnModeHotspot.setTextSize(13);
        btnModeHotspot.setPadding(0, dp(10), 0, dp(10));
        btnModeHotspot.setOnClickListener(v -> selectHotspotMode());
        switchRow.addView(btnModeHotspot, new LinearLayout.LayoutParams(0, -2, 1f));

        modeCard.addView(switchRow);

        // إعدادات نقطة الاتصال (تظهر عند اختيار نقطة الاتصال)
        hotspotBox = new LinearLayout(this);
        hotspotBox.setOrientation(LinearLayout.VERTICAL);
        hotspotBox.setVisibility(LinearLayout.GONE);
        LinearLayout.LayoutParams hbLp = new LinearLayout.LayoutParams(-1, -2);
        hbLp.topMargin = dp(10);
        modeCard.addView(hotspotBox, hbLp);

        LinearLayout netRow = new LinearLayout(this);
        netRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnHost = makeButton("مضيف (X)", COLOR_PRIMARY);
        btnHost.setTextSize(12);
        btnHost.setPadding(dp(8), dp(9), dp(8), dp(9));
        btnHost.setOnClickListener(v -> startHost());
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(0, -2, 0.9f);
        hLp.rightMargin = dp(6);
        netRow.addView(btnHost, hLp);

        etHostIp = new EditText(this);
        etHostIp.setHint("IP المضيف");
        etHostIp.setHintTextColor(COLOR_MUTED);
        etHostIp.setTextColor(COLOR_TEXT);
        etHostIp.setTextSize(13);
        etHostIp.setInputType(InputType.TYPE_CLASS_TEXT);
        etHostIp.setPadding(dp(10), dp(8), dp(10), dp(8));
        etHostIp.setBackground(makeRoundedBg(COLOR_CARD, 12));
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(0, -2, 1.1f);
        eLp.rightMargin = dp(6);
        netRow.addView(etHostIp, eLp);

        Button btnConnect = makeButton("اتصال (O)", COLOR_GREEN);
        btnConnect.setTextSize(12);
        btnConnect.setPadding(dp(8), dp(9), dp(8), dp(9));
        btnConnect.setOnClickListener(v -> connectToHost());
        netRow.addView(btnConnect, new LinearLayout.LayoutParams(0, -2, 0.9f));

        hotspotBox.addView(netRow);

        // حالة اللعبة والنتيجة
        LinearLayout infoCard = makeCard(COLOR_SURFACE, 16);
        infoCard.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(-1, -2);
        infoLp.topMargin = dp(10);
        root.addView(infoCard, infoLp);

        tvStatus = new TextView(this);
        tvStatus.setTextColor(COLOR_TEXT);
        tvStatus.setTextSize(14);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        tvStatus.setGravity(Gravity.CENTER);
        infoCard.addView(tvStatus);

        tvScore = new TextView(this);
        tvScore.setTextColor(COLOR_MUTED);
        tvScore.setTextSize(13);
        tvScore.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(-1, -2);
        scLp.topMargin = dp(6);
        infoCard.addView(tvScore, scLp);

        // شبكة 3x3
        LinearLayout gridBox = makeCard(COLOR_SURFACE, 16);
        gridBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams grLp = new LinearLayout.LayoutParams(-1, -2);
        grLp.topMargin = dp(10);
        root.addView(gridBox, grLp);

        for (int r = 0; r < 3; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-1, dp(92));
            if (r > 0) rLp.topMargin = dp(8);

            for (int c = 0; c < 3; c++) {
                final int idx = r * 3 + c;
                Button cell = new Button(this);
                cell.setText("");
                cell.setTextSize(30);
                cell.setTypeface(Typeface.DEFAULT_BOLD);
                cell.setAllCaps(false);
                cell.setBackground(makeRoundedBg(COLOR_CARD, 14));
                cell.setOnClickListener(v -> onCellClicked(idx));

                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, -1, 1f);
                if (c > 0) cLp.leftMargin = dp(8);
                row.addView(cell, cLp);
                cellButtons[idx] = cell;
            }
            gridBox.addView(row, rLp);
        }

        // زر جولة جديدة
        Button btnRestart = makeButton("جولة جديدة", COLOR_PRIMARY);
        btnRestart.setTextSize(14);
        btnRestart.setPadding(0, dp(12), 0, dp(12));
        btnRestart.setOnClickListener(v -> {
            resetBoard("X");
            if ("HOTSPOT".equals(gameMode) && connected) {
                sendMessage("RESTART");
            }
        });
        LinearLayout.LayoutParams resLp = new LinearLayout.LayoutParams(-1, -2);
        resLp.topMargin = dp(12);
        root.addView(btnRestart, resLp);

        setContentView(scroll);
        selectBotMode();
    }

    private void selectBotMode() {
        closeConnections();
        gameMode = "BOT";
        connected = false;
        mySymbol = "X";
        botSymbol = "O";
        hotspotBox.setVisibility(LinearLayout.GONE);
        btnModeBot.setBackground(makeRoundedBg(COLOR_PURPLE, 12));
        btnModeHotspot.setBackground(makeRoundedBg(COLOR_CARD, 12));
        resetBoard("X");
        updateStatus("وضع اللعب: ضد الروبوت — دورك الآن (X)");
    }

    private void selectHotspotMode() {
        closeConnections();
        gameMode = "HOTSPOT";
        connected = false;
        hotspotBox.setVisibility(LinearLayout.VISIBLE);
        btnModeBot.setBackground(makeRoundedBg(COLOR_CARD, 12));
        btnModeHotspot.setBackground(makeRoundedBg(COLOR_PRIMARY, 12));
        resetBoard("X");
        updateStatus("اختر (مضيف X) أو اكتب IP المضيف واضغط (اتصال O)");
    }

    private void startHost() {
        closeConnections();
        mySymbol = "X";
        connected = false;
        updateStatus("بانتظار صاحبك على IP: " + getLocalIpAddress());

        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                Socket client = serverSocket.accept();
                socket = client;
                setupStreamsAndListen(client);
            } catch (Exception e) {
                runOnUiThread(() -> updateStatus("تعذر فتح المضيف: " + e.getMessage()));
            }
        }).start();
    }

    private void connectToHost() {
        String ip = etHostIp.getText().toString().trim();
        if (ip.isEmpty()) {
            Toast.makeText(this, "اكتب IP جهاز المضيف أولاً", Toast.LENGTH_SHORT).show();
            return;
        }

        closeConnections();
        mySymbol = "O";
        connected = false;
        updateStatus("جاري الاتصال بـ " + ip + " ...");

        new Thread(() -> {
            try {
                Socket s = new Socket(ip, PORT);
                socket = s;
                setupStreamsAndListen(s);
            } catch (Exception e) {
                runOnUiThread(() -> updateStatus("فشل الاتصال: تأكد من نفس نقطة الاتصال والـ IP"));
            }
        }).start();
    }

    private void setupStreamsAndListen(Socket s) {
        try {
            outWriter = new PrintWriter(
                    new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), "UTF-8")), true);
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(s.getInputStream(), "UTF-8"));

            runOnUiThread(() -> {
                connected = true;
                resetBoard("X");
                updateStatus("تم الاتصال! رمزك (" + mySymbol + ") — الدور الآن لـ X");
            });

            String line;
            while ((line = reader.readLine()) != null) {
                final String msg = line.trim();
                runOnUiThread(() -> handleRemoteMessage(msg));
            }
        } catch (Exception ignored) {
        } finally {
            runOnUiThread(() -> {
                if ("HOTSPOT".equals(gameMode)) {
                    connected = false;
                    updateStatus("انقطع الاتصال — أعد المحاولة");
                }
            });
        }
    }

    private void handleRemoteMessage(String msg) {
        if (msg.startsWith("MOVE:")) {
            String[] parts = msg.split(":");
            if (parts.length == 3) {
                try {
                    int idx = Integer.parseInt(parts[1]);
                    String sym = parts[2];
                    applyMove(idx, sym, false);
                } catch (Exception ignored) {
                }
            }
        } else if ("RESTART".equals(msg)) {
            resetBoard("X");
            Toast.makeText(this, "بدأ الطرف الآخر جولة جديدة", Toast.LENGTH_SHORT).show();
        }
    }

    private void sendMessage(String msg) {
        if (!connected || outWriter == null) return;
        new Thread(() -> {
            try {
                outWriter.println(msg);
            } catch (Exception ignored) {
            }
        }).start();
    }

    private void onCellClicked(int idx) {
        if (gameOver) return;
        if (board[idx] != null) return;

        if ("BOT".equals(gameMode)) {
            if (!mySymbol.equals(currentTurn)) return;
            applyMove(idx, mySymbol, false);
            if (!gameOver && botSymbol.equals(currentTurn)) {
                int botIdx = chooseBotMove();
                if (botIdx != -1) {
                    applyMove(botIdx, botSymbol, false);
                }
            }
        } else {
            if (!connected) {
                Toast.makeText(this, "اتصل بالجهاز الآخر أولاً", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!mySymbol.equals(currentTurn)) {
                Toast.makeText(this, "ليس دورك الآن", Toast.LENGTH_SHORT).show();
                return;
            }
            applyMove(idx, mySymbol, true);
        }
    }

    private int chooseBotMove() {
        // 1. فوز مباشر للروبوت إن أمكن
        int winMove = findWinningCell(botSymbol);
        if (winMove != -1) return winMove;

        // 2. منع فوز اللاعب إن كان قريباً
        int blockMove = findWinningCell(mySymbol);
        if (blockMove != -1) return blockMove;

        // 3. أخذ الوسط إن كان متاحاً
        if (board[4] == null) return 4;

        // 4. أخذ زاوية متاحة عشوائياً
        int[] corners = {0, 2, 6, 8};
        ArrayList<Integer> freeCorners = new ArrayList<>();
        for (int c : corners) {
            if (board[c] == null) freeCorners.add(c);
        }
        if (!freeCorners.isEmpty()) {
            return freeCorners.get(random.nextInt(freeCorners.size()));
        }

        // 5. أي خانة فارغة
        ArrayList<Integer> freeAll = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            if (board[i] == null) freeAll.add(i);
        }
        if (freeAll.isEmpty()) return -1;
        return freeAll.get(random.nextInt(freeAll.size()));
    }

    private int findWinningCell(String sym) {
        int[][] lines = {
                {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
                {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
                {0, 4, 8}, {2, 4, 6}
        };
        for (int[] line : lines) {
            int countSym = 0;
            int emptyIdx = -1;
            for (int pos : line) {
                if (sym.equals(board[pos])) countSym++;
                else if (board[pos] == null) emptyIdx = pos;
            }
            if (countSym == 2 && emptyIdx != -1) {
                return emptyIdx;
            }
        }
        return -1;
    }

    private void applyMove(int idx, String sym, boolean sendOverNetwork) {
        if (idx < 0 || idx >= 9 || board[idx] != null || gameOver) return;

        board[idx] = sym;
        Button cell = cellButtons[idx];
        cell.setText(sym);
        cell.setTextColor("X".equals(sym) ? COLOR_RED : COLOR_BLUE_O);

        if (sendOverNetwork) {
            sendMessage("MOVE:" + idx + ":" + sym);
        }

        String winner = checkWinner();
        if (winner != null) {
            gameOver = true;
            if ("X".equals(winner)) scoreX++;
            else if ("O".equals(winner)) scoreO++;
            updateScore();
            if ("BOT".equals(gameMode)) {
                updateStatus("X".equals(winner) ? "أنت فزت (X)!" : "الروبوت فاز (O)!");
            } else {
                updateStatus("الفائز في الجولة: " + winner);
            }
            return;
        }

        if (isBoardFull()) {
            gameOver = true;
            updateStatus("تعادل! اضغط جولة جديدة");
            return;
        }

        currentTurn = "X".equals(sym) ? "O" : "X";
        if ("BOT".equals(gameMode)) {
            updateStatus(mySymbol.equals(currentTurn) ? "دورك الآن (X)" : "دور الروبوت (O)...");
        } else {
            updateStatus(mySymbol.equals(currentTurn)
                    ? "دورك الآن (" + mySymbol + ")"
                    : "بانتظار الطرف الآخر (" + currentTurn + ")...");
        }
    }

    private String checkWinner() {
        int[][] lines = {
                {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
                {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
                {0, 4, 8}, {2, 4, 6}
        };
        for (int[] line : lines) {
            String a = board[line[0]];
            if (a != null && a.equals(board[line[1]]) && a.equals(board[line[2]])) {
                return a;
            }
        }
        return null;
    }

    private boolean isBoardFull() {
        for (String s : board) {
            if (s == null) return false;
        }
        return true;
    }

    private void resetBoard(String starter) {
        for (int i = 0; i < 9; i++) {
            board[i] = null;
            if (cellButtons[i] != null) {
                cellButtons[i].setText("");
            }
        }
        gameOver = false;
        currentTurn = starter;
        if ("BOT".equals(gameMode)) {
            updateStatus("دورك الآن (X)");
        } else if (connected) {
            updateStatus(mySymbol.equals(currentTurn)
                    ? "دورك الآن (" + mySymbol + ")"
                    : "بانتظار الطرف الآخر (" + currentTurn + ")...");
        }
        updateScore();
    }

    private void updateStatus(String text) {
        if (tvStatus != null) tvStatus.setText(text);
    }

    private void updateScore() {
        if (tvScore != null) {
            if ("BOT".equals(gameMode)) {
                tvScore.setText("النتيجة: أنت X (" + scoreX + ")  -  الروبوت O (" + scoreO + ")");
            } else {
                tvScore.setText("النتيجة: X (" + scoreX + ")  -  O (" + scoreO + ")");
            }
        }
    }

    private String getLocalIpAddress() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                Enumeration<InetAddress> addresses = ni.getInetAddresses();
                while (addresses != null && addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (!addr.isLoopbackAddress() && addr instanceof Inet4Address) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "غير معروف";
    }

    private void closeConnections() {
        try {
            if (socket != null) socket.close();
        } catch (Exception ignored) {
        }
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (Exception ignored) {
        }
        socket = null;
        serverSocket = null;
        outWriter = null;
    }

    @Override
    protected void onDestroy() {
        closeConnections();
        super.onDestroy();
    }

    private LinearLayout makeCard(int bgColor, int radiusDp) {
        LinearLayout card = new LinearLayout(this);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(makeRoundedBg(bgColor, radiusDp));
        return card;
    }

    private Button makeButton(String text, int bgColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setAllCaps(false);
        btn.setBackground(makeRoundedBg(bgColor, 12));
        return btn;
    }

    private GradientDrawable makeRoundedBg(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(dp(1), COLOR_BORDER);
        return d;
    }
}
