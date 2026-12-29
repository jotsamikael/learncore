package com.dodibo.learncore.elearningcore.mini_game;

import com.dodibo.learncore.common.tenant.TenantStaffResolver;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.mini_game.dto.AdminMiniGameResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.CalculationSettings;
import com.dodibo.learncore.elearningcore.mini_game.dto.CreateMiniGameRequest;
import com.dodibo.learncore.elearningcore.mini_game.dto.SpeedQuizSettings;
import com.dodibo.learncore.elearningcore.mini_game.dto.UpdateMiniGameRequest;
import com.dodibo.learncore.elearningcore.mini_game.enums.MiniGameType;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.exception.ResourceNotFoundException;
import com.dodibo.learncore.tenant.Tenant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminMiniGameServiceImpl implements AdminMiniGameService {

    private final MiniGameRepository miniGameRepository;
    private final CategoryRepository categoryRepository;
    private final MiniGameMapper miniGameMapper;
    private final TenantStaffResolver tenantStaffResolver;

    @Override
    @Transactional(readOnly = true)
    public List<AdminMiniGameResponse> getGames() {
        return findGames(tenantStaffResolver.requireCallerTenantId()).stream()
                .map(miniGameMapper::toAdminResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AdminMiniGameResponse getGame(String uuid) {
        return miniGameMapper.toAdminResponse(requireGame(uuid));
    }

    @Override
    @Transactional
    public AdminMiniGameResponse createGame(CreateMiniGameRequest request) {
        Tenant tenant = tenantStaffResolver.requireCallerTenant();
        MiniGame game = MiniGame.builder()
                .tenant(tenant)
                .name(request.name().strip())
                .type(request.type())
                .durationSeconds(request.durationSeconds())
                .displayOrder(request.displayOrder() == null ? lastPosition(tenant.getId()) : request.displayOrder())
                .build();
        applySettings(game, request.speedQuiz(), request.calculation());
        return miniGameMapper.toAdminResponse(miniGameRepository.save(game));
    }

    @Override
    @Transactional
    public AdminMiniGameResponse updateGame(String uuid, UpdateMiniGameRequest request) {
        MiniGame game = requireGame(uuid);
        game.setName(request.name().strip());
        game.setDurationSeconds(request.durationSeconds());
        if (request.displayOrder() != null) {
            game.setDisplayOrder(request.displayOrder());
        }
        applySettings(game, request.speedQuiz(), request.calculation());
        return miniGameMapper.toAdminResponse(miniGameRepository.save(game));
    }

    @Override
    @Transactional
    public void deleteGame(String uuid) {
        MiniGame game = requireGame(uuid);
        game.setDeleted(true);
        miniGameRepository.save(game);
    }

    /** Each type has its own settings: they must be there, and those of another type must not. */
    private void applySettings(MiniGame game, SpeedQuizSettings speedQuiz, CalculationSettings calculation) {
        boolean isSpeedQuiz = game.getType() == MiniGameType.SPEED_QUIZ;
        boolean isCalculation = game.getType() == MiniGameType.CALCULATION;
        if (isSpeedQuiz != (speedQuiz != null) || isCalculation != (calculation != null)) {
            throw new OperationNotPermittedException("A " + game.getType() + " needs "
                    + (isSpeedQuiz ? "speedQuiz and no calculation" : "calculation and no speedQuiz"));
        }
        if (isSpeedQuiz) {
            game.setCategory(findCategory(speedQuiz.categoryUuid(), game.getTenant().getId()));
        } else {
            game.setOperations(calculation.operations().stream().distinct().sorted().toList());
            game.setMaxNumber(calculation.maxNumber());
        }
    }

    private Category findCategory(String uuid, Long tenantId) {
        if (!StringUtils.hasText(uuid)) {
            return null;
        }
        return categoryRepository.findByUuidAndTenantIdAndIsDeletedFalse(uuid, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + uuid));
    }

    private int lastPosition(Long tenantId) {
        List<MiniGame> games = findGames(tenantId);
        return games.isEmpty() ? 0 : games.getLast().getDisplayOrder() + 1;
    }

    private List<MiniGame> findGames(Long tenantId) {
        return miniGameRepository.findByTenant_IdAndIsDeletedFalseOrderByDisplayOrderAscIdAsc(tenantId);
    }

    private MiniGame requireGame(String uuid) {
        return miniGameRepository
                .findByUuidAndTenant_IdAndIsDeletedFalse(uuid, tenantStaffResolver.requireCallerTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Mini-game not found: " + uuid));
    }
}
