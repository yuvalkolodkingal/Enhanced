package com.kolodkingal.enhanced.shangchi;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Shang-Chi's Ten Rings (3.36): five on each arm, and never more than ten. Every power of the Rings borrows some of them
 * ({@link #take}) and has them only until they are back on his arms ({@link #comeBack}); what is not on his arms cannot be
 * used by another power. Pure counting: no Minecraft class, so that the rule can be tested by itself.
 */
public final class RingPool {
    public static final int PER_ARM = 5;
    public static final int ALL = PER_ARM * 2;

    /** Rings that are away from his arms: how many of the main arm's and of the off arm's, and when they are back. */
    public static final class Loan {
        final int main;
        final int off;
        /** The game time they are on his arms again; negative while the power still holds them. */
        long backAt = -1;

        private Loan(int main, int off) {
            this.main = main;
            this.off = off;
        }

        public int count() {
            return main + off;
        }
    }

    private final List<Loan> loans = new ArrayList<>();

    /** The rings on his main arm now. */
    public int main() {
        int n = PER_ARM;
        for (Loan loan : loans) {
            n -= loan.main;
        }
        return n;
    }

    /** The rings on his other arm now. */
    public int off() {
        int n = PER_ARM;
        for (Loan loan : loans) {
            n -= loan.off;
        }
        return n;
    }

    public int left() {
        return main() + off();
    }

    /**
     * Takes {@code count} rings off his arms, or null (and nothing is taken) if fewer are there. They leave both arms alike,
     * the fuller first; with {@code oneArm} all of one arm, if one has as many (the whip hangs from one hand).
     */
    @Nullable
    public Loan take(int count, boolean oneArm) {
        int main = main();
        int off = off();
        if (count <= 0 || count > main + off) {
            return null;
        }
        int fromMain = 0;
        int fromOff = 0;
        if (oneArm && main >= count) {
            fromMain = count;
        } else if (oneArm && off >= count) {
            fromOff = count;
        } else {
            for (int i = 0; i < count; i++) {
                if (main - fromMain >= off - fromOff) {
                    fromMain++;
                } else {
                    fromOff++;
                }
            }
        }
        Loan loan = new Loan(fromMain, fromOff);
        loans.add(loan);
        return loan;
    }

    /** The rings of the loan are on their way: they are on his arms again at {@code backAt}. */
    public void comeBack(@Nullable Loan loan, long backAt) {
        if (loan != null && loan.backAt < 0) {
            loan.backAt = backAt;
        }
    }

    /** The rings of the loan are on his arms at once. */
    public void giveBack(@Nullable Loan loan) {
        loans.remove(loan);
    }

    /** Puts the rings that have arrived back on his arms. @return whether any did */
    public boolean tick(long now) {
        boolean any = false;
        for (Iterator<Loan> it = loans.iterator(); it.hasNext(); ) {
            Loan loan = it.next();
            if (loan.backAt >= 0 && now >= loan.backAt) {
                it.remove();
                any = true;
            }
        }
        return any;
    }
}
