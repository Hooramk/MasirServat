import ir.hooranet.vpnmanager.SubscriptionRules;
import java.time.*;
public class SubscriptionRulesTest {
    private static void equal(long expected, long actual) {
        if (expected != actual) throw new AssertionError(expected + " != " + actual);
    }
    public static void main(String[] args) {
        for(int months:new int[]{1,3,6}) {
            equal(500000L*months, SubscriptionRules.total(500000L,months));
            equal(700000L*months, SubscriptionRules.total(700000L,months));
            equal(1000000L*months, SubscriptionRules.total(1000000L,months));
            equal(825000L*months, SubscriptionRules.total(825000L,months));
        }
        ZoneId zone=ZoneId.of("Asia/Tehran");
        LocalDate date=LocalDate.of(2026,12,29);
        long expiry=date.atTime(12,0).atZone(zone).toInstant().toEpochMilli();
        for(int d=-1;d<=4;d++) {
            long now=date.plusDays(d).atStartOfDay(zone).toInstant().toEpochMilli();
            if(SubscriptionRules.shouldArchive(expiry,now,zone)!=(d>3))throw new AssertionError("day "+d);
        }
        if(SubscriptionRules.shouldArchive(0,expiry,zone))throw new AssertionError("missing expiry");
        System.out.println("Pricing and four-day archive boundary passed");
    }
}
