package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.auth.ChangePasswordCommand;
import com.autolendio.autolendio_analytics.domain.exception.InvalidCurrentPasswordException;
import com.autolendio.autolendio_analytics.domain.model.User;
import com.autolendio.autolendio_analytics.domain.port.in.ChangePasswordUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.UserQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ChangePasswordService implements ChangePasswordUseCase {

    private final UserQueryPort userQueryPort;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void changePassword(ChangePasswordCommand command) {
        User user = userQueryPort.findById(command.userId())
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + command.userId()));

        if (!user.isPasswordValid(command.currentPassword(), passwordEncoder)) {
            throw new InvalidCurrentPasswordException();
        }

        String newHash = passwordEncoder.encode(command.newPassword());
        userQueryPort.save(user.withNewPassword(newHash));
    }
}
