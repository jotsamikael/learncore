package com.dodibo.learncore.elearningcore.competency;

import com.dodibo.learncore.elearningcore.competency.dto.SubjectCompetenciesResponse;

import java.util.List;

public interface StudentCompetencyService {

    List<SubjectCompetenciesResponse> getCompetencies();
}
