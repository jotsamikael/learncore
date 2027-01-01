package com.dodibo.learncore.elearningcore.programme.dto;

/** The programme of the day in three numbers, for the home screen. */
public record ProgrammeSummary(int totalItems, int doneItems, int remainingMinutes) {

    public static ProgrammeSummary of(DailyProgrammeResponse programme) {
        int done = (int) programme.items().stream().filter(DailyProgrammeResponse.Item::done).count();
        return new ProgrammeSummary(programme.items().size(), done, programme.remainingMinutes());
    }
}
