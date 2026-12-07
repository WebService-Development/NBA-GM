package com.nbagm.simulation;

import com.nbagm.entity.Position;
import com.nbagm.simulation.SimulatedGame.PlayerLine;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/**
 * 종합 능력치(rating) 하나로 경기를 계산하는 MVP 엔진.
 *
 * <ol>
 *   <li>팀 전력: 능력치 상위 8명의 가중 평균 (주전 5명 1.0, 벤치 3명 0.5)</li>
 *   <li>기대 점수 차: (홈 전력 - 원정 전력 + 홈 이점) × MARGIN_PER_RATING</li>
 *   <li>점수: 110 ± 기대 점수 차의 절반 + 정규분포 노이즈, 동점이면 연장</li>
 *   <li>선수 기록: 팀 득점·리바운드·어시스트를 출전 시간과 능력치·포지션 비율로 나눈다</li>
 * </ol>
 * 같은 seed면 항상 같은 결과가 나온다.
 */
@Component
public class SimpleGameEngine implements GameEngine {
    public static final int ROTATION_SIZE = 8;
    public static final int STARTERS = 5;

    static final double HOME_ADVANTAGE = 1.5;
    static final double MARGIN_PER_RATING = 1.0;
    static final double BASE_SCORE = 110;
    static final double SCORE_NOISE = 8;
    static final int MAX_OVERTIMES = 10;

    /** 로테이션 8명의 기본 출전 시간(분). 합계 240 = 48분 × 5명. */
    private static final int[] MINUTES = {36, 34, 33, 32, 30, 28, 24, 23};
    private static final int OVERTIME_MINUTES = 5;

    @Override
    public SimulatedGame play(SimulationTeam home, SimulationTeam away, long seed) {
        // java.util.Random은 연속된 seed(1, 2, 3…)의 첫 값들이 서로 비슷하게 나와 결과가 한쪽으로 쏠린다.
        // SplittableRandom은 seed를 섞어 쓰므로 연속 seed에서도 고르게 분포한다.
        RandomGenerator random = new SplittableRandom(seed);
        List<SimulationPlayer> homeRotation = rotation(home);
        List<SimulationPlayer> awayRotation = rotation(away);
        double homePower = power(homeRotation);
        double awayPower = power(awayRotation);

        double margin = (homePower - awayPower + HOME_ADVANTAGE) * MARGIN_PER_RATING;
        int homeScore = (int) Math.round(BASE_SCORE + margin / 2 + random.nextGaussian() * SCORE_NOISE);
        int awayScore = (int) Math.round(BASE_SCORE - margin / 2 + random.nextGaussian() * SCORE_NOISE);

        int overtimes = 0;
        while (homeScore == awayScore) {
            overtimes++;
            // 연장 5분은 정규 시간의 약 1/10. 마지막 연장에서는 무조건 승부를 낸다.
            homeScore += (int) Math.round(11 + margin / 20 + random.nextGaussian() * 3);
            awayScore += (int) Math.round(11 - margin / 20 + random.nextGaussian() * 3);
            if (homeScore == awayScore && overtimes >= MAX_OVERTIMES) {
                homeScore += random.nextBoolean() ? 1 : 0;
                awayScore += homeScore > awayScore ? 0 : 1;
            }
        }

        List<PlayerLine> homeLines = lines(homeRotation, homeScore, overtimes, random);
        List<PlayerLine> awayLines = lines(awayRotation, awayScore, overtimes, random);
        return new SimulatedGame(homeScore, awayScore, (int) Math.round(homePower), (int) Math.round(awayPower),
                overtimes, homeLines, awayLines);
    }

    /** 능력치 내림차순, 같으면 id 오름차순으로 상위 8명. 순서가 결정적이어야 seed 재현이 된다. */
    static List<SimulationPlayer> rotation(SimulationTeam team) {
        if (team.players().size() < STARTERS) {
            throw new IllegalArgumentException("경기에 필요한 선수가 부족합니다. 최소 " + STARTERS + "명");
        }
        return team.players().stream()
                .sorted(Comparator.comparingInt(SimulationPlayer::rating).reversed()
                        .thenComparing(SimulationPlayer::id))
                .limit(ROTATION_SIZE)
                .toList();
    }

    static double power(List<SimulationPlayer> rotation) {
        double weighted = 0;
        double weights = 0;
        for (int i = 0; i < rotation.size(); i++) {
            double weight = i < STARTERS ? 1.0 : 0.5;
            weighted += rotation.get(i).rating() * weight;
            weights += weight;
        }
        return weighted / weights;
    }

    private static List<PlayerLine> lines(List<SimulationPlayer> rotation, int points, int overtimes, RandomGenerator random) {
        int[] minutes = minutes(rotation.size(), overtimes);
        int rebounds = (int) Math.max(30, Math.round(44 + random.nextGaussian() * 4));
        int assists = (int) Math.max(12, Math.round(24 + random.nextGaussian() * 3));

        double[] scoring = new double[rotation.size()];
        double[] boards = new double[rotation.size()];
        double[] passing = new double[rotation.size()];
        for (int i = 0; i < rotation.size(); i++) {
            SimulationPlayer player = rotation.get(i);
            double skill = Math.pow(Math.max(1, player.rating()) / 75.0, 3); // rating 0이어도 비율이 0이 되지 않게
            double luck = Math.max(0.3, 1 + random.nextGaussian() * 0.25);
            scoring[i] = minutes[i] * skill * luck;
            boards[i] = minutes[i] * reboundWeight(player.position()) * Math.max(0.3, 1 + random.nextGaussian() * 0.3);
            passing[i] = minutes[i] * assistWeight(player.position()) * skill
                    * Math.max(0.3, 1 + random.nextGaussian() * 0.3);
        }
        int[] playerPoints = apportion(points, scoring);
        int[] playerRebounds = apportion(rebounds, boards);
        int[] playerAssists = apportion(assists, passing);

        List<PlayerLine> lines = new ArrayList<>();
        for (int i = 0; i < rotation.size(); i++) {
            lines.add(new PlayerLine(rotation.get(i).id(), i < STARTERS, minutes[i],
                    playerPoints[i], playerRebounds[i], playerAssists[i]));
        }
        return lines;
    }

    /** 로테이션 인원에 맞춰 240분(+연장)을 나눈다. 8명 미만이면 남는 시간을 앞 선수부터 채운다. */
    static int[] minutes(int players, int overtimes) {
        int[] minutes = new int[players];
        int total = 240 + overtimes * OVERTIME_MINUTES * 5;
        int assigned = 0;
        for (int i = 0; i < players; i++) {
            minutes[i] = MINUTES[i];
            assigned += minutes[i];
        }
        for (int i = 0; assigned < total; i = (i + 1) % players) {
            if (minutes[i] < 48 + overtimes * OVERTIME_MINUTES) {
                minutes[i]++;
                assigned++;
            }
        }
        return minutes;
    }

    private static double reboundWeight(Position position) {
        return switch (position) {
            case C -> 1.7;
            case PF -> 1.35;
            case SF -> 1.0;
            case SG -> 0.75;
            case PG -> 0.65;
        };
    }

    private static double assistWeight(Position position) {
        return switch (position) {
            case PG -> 2.0;
            case SG -> 1.15;
            case SF -> 0.95;
            case PF -> 0.7;
            case C -> 0.55;
        };
    }

    /** total을 비율대로 정수로 나눈다 (최대 나머지 방식). 합계가 정확히 total이 된다. */
    static int[] apportion(int total, double[] weights) {
        double sum = 0;
        for (double weight : weights) sum += weight;
        int[] result = new int[weights.length];
        if (!(sum > 0)) {
            // 비율을 정할 수 없으면 고르게 나눈다
            return apportion(total, filled(weights.length));
        }
        double[] remainders = new double[weights.length];
        int assigned = 0;
        for (int i = 0; i < weights.length; i++) {
            double exact = total * weights[i] / sum;
            result[i] = (int) Math.floor(exact);
            remainders[i] = exact - result[i];
            assigned += result[i];
        }
        while (assigned < total) {
            int best = 0;
            for (int i = 1; i < remainders.length; i++) {
                if (remainders[i] > remainders[best]) best = i;
            }
            result[best]++;
            remainders[best] = -1;
            assigned++;
        }
        return result;
    }

    private static double[] filled(int length) {
        double[] weights = new double[length];
        java.util.Arrays.fill(weights, 1);
        return weights;
    }
}
