package com.jurassicpay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Records daily balance points for the Main tab chart, Profit HUD sparkline, and recent logs.
 */
public class BalanceHistory {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("jurassicpay-history.json");
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
    private static BalanceHistory INSTANCE;

    public String date = LocalDate.now().toString();
    public List<Point> points = new ArrayList<>();
    public List<LogEntry> logs = new ArrayList<>();
    public String bestDay = "0";
    public String worstDay = "0";
    public String cumulativeNet = "0";
    public int daysTracked = 1;

    public record Point(int minuteOfDay, double value) {}
    public record LogEntry(String time, String text, boolean incoming) {}

    public static BalanceHistory get() {
        if (INSTANCE == null) {
            INSTANCE = load();
            INSTANCE.checkRollover();
        }
        return INSTANCE;
    }

    public void checkRollover() {
        String today = LocalDate.now().toString();
        if (!today.equals(date)) {
            BigDecimal prevNet = ProfitTracker.get().getNetProfit();
            if (prevNet.compareTo(bd(bestDay)) > 0) bestDay = prevNet.toPlainString();
            if (prevNet.compareTo(bd(worstDay)) < 0) worstDay = prevNet.toPlainString();
            cumulativeNet = bd(cumulativeNet).add(prevNet).toPlainString();
            daysTracked++;
            date = today;
            points.clear();
            ProfitTracker.get().resetDay();
            save();
        }
    }

    /**
     * Always appends a new point so rapid same-minute payments still draw a connected chart line.
     */
    public void recordPoint(BigDecimal netProfit) {
        checkRollover();
        LocalTime now = LocalTime.now();
        int mod = now.getHour() * 60 + now.getMinute();
        double val = netProfit.doubleValue();
        // Always anchor day start at $0 so chart immediately renders a connected line
        if (points.isEmpty() && Math.abs(val) > 0.0001) {
            points.add(new Point(Math.max(0, mod - 1), 0.0));
        }
        points.add(new Point(mod, val));
        if (points.size() > 300) {
            points.remove(0);
        }
        if (netProfit.compareTo(bd(bestDay)) > 0) bestDay = netProfit.toPlainString();
        if (netProfit.compareTo(bd(worstDay)) < 0) worstDay = netProfit.toPlainString();
        save();
    }

    public void addLog(String text, boolean incoming) {
        logs.add(0, new LogEntry(LocalTime.now().format(HM), text, incoming));
        if (logs.size() > 40) logs.remove(logs.size() - 1);
        save();
    }

    public BigDecimal getBestDay() { return bd(bestDay); }
    public BigDecimal getWorstDay() { return bd(worstDay); }
    public BigDecimal getAverageDay() {
        BigDecimal total = bd(cumulativeNet).add(ProfitTracker.get().getNetProfit());
        return total.divide(BigDecimal.valueOf(Math.max(1, daysTracked)), java.math.RoundingMode.HALF_UP);
    }

    private static BigDecimal bd(String s) {
        try { return new BigDecimal(s); } catch (Exception e) { return BigDecimal.ZERO; }
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException ignored) {}
    }

    private static BalanceHistory load() {
        try {
            if (Files.exists(FILE)) {
                BalanceHistory bh = GSON.fromJson(Files.readString(FILE), BalanceHistory.class);
                if (bh != null) return bh;
            }
        } catch (Exception ignored) {}
        return new BalanceHistory();
    }
}
