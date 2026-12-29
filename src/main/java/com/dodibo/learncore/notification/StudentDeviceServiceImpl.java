package com.dodibo.learncore.notification;

import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.notification.dto.RegisterDeviceRequest;
import com.dodibo.learncore.security.SecurityUtils;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class StudentDeviceServiceImpl implements StudentDeviceService {

    private final StudentDeviceRepository studentDeviceRepository;
    private final StudentRepository studentRepository;
    private final Clock clock;

    @Override
    @Transactional
    public void register(RegisterDeviceRequest request) {
        // Locked, so that the same request sent twice at once does not save the phone twice
        Student student = studentRepository.findByIdForUpdate(SecurityUtils.getCurrentUser().getId())
                .orElseThrow(() -> new OperationNotPermittedException("Only students receive notifications"));
        StudentDevice device = studentDeviceRepository.findByToken(request.token())
                .orElseGet(() -> StudentDevice.builder().token(request.token()).build());
        device.setStudent(student);
        device.setPlatform(request.platform());
        device.setRegisteredAt(LocalDateTime.now(clock));
        studentDeviceRepository.save(device);
    }

    @Override
    @Transactional
    public void remove(String token) {
        studentDeviceRepository.deleteByTokenAndStudent_Id(token, SecurityUtils.getCurrentUser().getId());
    }
}
