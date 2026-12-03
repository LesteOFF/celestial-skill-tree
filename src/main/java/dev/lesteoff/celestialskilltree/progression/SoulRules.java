package dev.lesteoff.celestialskilltree.progression;

import java.util.List;

public record SoulRules(List<Integer> gradeStarts, double xpBase, double xpExponent, double bonusPerLevel,
                        double sealAtNormal, double sealAtMarshal, int bossSlots) {
    private static final int MARSHAL_GRADE = 5;
    private static final int KNIGHT_GRADE = 2;

    public SoulRules {
        gradeStarts = List.copyOf(gradeStarts);
    }

    public int gradeOf(int level) {
        int grade = 0;
        for (int i = 0; i < gradeStarts.size(); i++) {
            if (level >= gradeStarts.get(i)) {
                grade = i;
            }
        }
        return grade;
    }

    public int maxLevel() {
        return gradeStarts.getLast();
    }

    public int gradeStart(int grade) {
        return gradeStarts.get(grade);
    }

    public double xpToNext(int level) {
        return xpBase * Math.pow(level, xpExponent);
    }

    public double levelBonus(int level) {
        return bonusPerLevel * (level - 1);
    }

    public double sealFraction(int grade) {
        return sealAtNormal + (sealAtMarshal - sealAtNormal) * Math.min(grade, MARSHAL_GRADE) / MARSHAL_GRADE;
    }

    public double power(boolean boss, int grade) {
        if (boss) {
            return sealFraction(grade);
        }
        return grade == 0 ? 1 : 1 + sealFraction(grade);
    }

    public boolean canName(int level) {
        return gradeOf(level) >= KNIGHT_GRADE;
    }

    public int slotsFor(boolean boss) {
        return boss ? bossSlots : 1;
    }

    public static int dismissCount(List<Integer> activeSlotsOldestFirst, int cap, int needed) {
        if (needed > cap) {
            return -1;
        }
        int free = cap - activeSlotsOldestFirst.stream().mapToInt(Integer::intValue).sum();
        int dismissed = 0;
        while (free < needed) {
            free += activeSlotsOldestFirst.get(dismissed++);
        }
        return dismissed;
    }
}
