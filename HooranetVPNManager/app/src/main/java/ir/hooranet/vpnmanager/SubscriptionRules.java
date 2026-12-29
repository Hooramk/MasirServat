package ir.hooranet.vpnmanager;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class SubscriptionRules {
    private SubscriptionRules() {}
    public static final long MAX_MONEY = 999999999999999L;
    public static final long MAX_MONTHLY = MAX_MONEY / 6;
    public static long total(long monthly, int months) {
        if (monthly < 0 || monthly > MAX_MONTHLY || (months != 1 && months != 3 && months != 6))
            throw new IllegalArgumentException("Invalid price or duration");
        return monthly * months;
    }
    public static boolean shouldArchive(long expiry, long now, ZoneId zone) {
        if (expiry <= 0) return false;
        LocalDate expiration = Instant.ofEpochMilli(expiry).atZone(zone).toLocalDate();
        LocalDate current = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        return current.isAfter(expiration.plusDays(3));
    }
}
