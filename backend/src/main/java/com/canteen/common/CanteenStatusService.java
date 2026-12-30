package com.canteen.common;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Set;

/**
 * Manages canteen operating status (OPEN / LUNCH_BREAK / HOLIDAY)
 * and calculates working-hour pickup deadlines (9:00-13:00, Lunch 13:00-15:00, 15:00-18:00 IST).
 */
@Service
public class CanteenStatusService {

    public static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    public static final LocalTime MORNING_OPEN = LocalTime.of(9, 0);
    public static final LocalTime LUNCH_START = LocalTime.of(13, 0);
    public static final LocalTime LUNCH_END = LocalTime.of(15, 0);
    public static final LocalTime EVENING_CLOSE = LocalTime.of(18, 0);
    public static final Set<String> VALID_STATUSES = Set.of("OPEN", "LUNCH_BREAK", "HOLIDAY");
    public static final String HOURS_LABEL = "9:00 AM - 1:00 PM | Lunch 1:00 PM - 3:00 PM | 3:00 PM - 6:00 PM";

    private final AppSettingService settingService;

    public CanteenStatusService(AppSettingService settingService) {
        this.settingService = settingService;
    }

    public record CanteenStatusView(
            String status,
            String note,
            boolean acceptingOrders,
            String hours,
            int readyPickupHours
    ) {}

    public CanteenStatusView getStatus() {
        String status = settingService.getString("canteen_status", "OPEN").toUpperCase();
        if (!VALID_STATUSES.contains(status)) {
            status = "OPEN";
        }
        String note = settingService.getString("canteen_note", "");
        int pickupHours = Math.max(1, settingService.getInt("collection_expiry_hours", 2));
        return new CanteenStatusView(status, note, "OPEN".equals(status), HOURS_LABEL, pickupHours);
    }

    public CanteenStatusView updateStatus(String rawStatus, String rawNote) {
        String normalized = rawStatus == null ? "" : rawStatus.trim().toUpperCase();
        if (!VALID_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("Invalid canteen status: " + normalized);
        }
        String note = rawNote == null ? "" : rawNote.trim();
        settingService.setString("canteen_status", normalized, "Current canteen operating status (OPEN/LUNCH_BREAK/HOLIDAY)");
        settingService.setString("canteen_note", note, "Optional notice shown when canteen is on lunch break or holiday");
        return getStatus();
    }

    /**
     * Adds working canteen minutes starting from {@code start}, skipping Lunch Break (1 PM - 3 PM)
     * and overnight closed hours (6 PM - 9 AM IST).
     */
    public Instant calculateReadyDeadline(Instant start, int pickupHours) {
        int remainingMinutes = Math.max(1, pickupHours) * 60;
        ZonedDateTime cursor = ZonedDateTime.ofInstant(start, INDIA);

        while (remainingMinutes > 0) {
            LocalDate date = cursor.toLocalDate();
            LocalTime time = cursor.toLocalTime();

            if (time.isBefore(MORNING_OPEN)) {
                cursor = ZonedDateTime.of(date, MORNING_OPEN, INDIA);
                continue;
            }
            if (!time.isBefore(LUNCH_START) && time.isBefore(LUNCH_END)) {
                cursor = ZonedDateTime.of(date, LUNCH_END, INDIA);
                continue;
            }
            if (!time.isBefore(EVENING_CLOSE)) {
                cursor = ZonedDateTime.of(date.plusDays(1), MORNING_OPEN, INDIA);
                continue;
            }

            LocalTime windowEnd = time.isBefore(LUNCH_START) ? LUNCH_START : EVENING_CLOSE;
            long available = java.time.Duration.between(time, windowEnd).toMinutes();
            if (available <= 0) {
                cursor = cursor.plusMinutes(1);
                continue;
            }
            long take = Math.min(remainingMinutes, available);
            cursor = cursor.plusMinutes(take);
            remainingMinutes -= (int) take;
        }
        return cursor.toInstant();
    }
}
