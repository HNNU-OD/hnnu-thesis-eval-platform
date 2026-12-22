package com.hnnu.thesiseval.config;

import com.hnnu.thesiseval.user.UserEntity;
import com.hnnu.thesiseval.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private final UserRepository userRepository;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public DataInitializer(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) return;
        userRepository.save(user("2022080101", "123456", "张明", "student", "2022080101", "信息科学与工程学院", "计算机科学与技术"));
        userRepository.save(user("2022080215", "123456", "王雨桐", "student", "2022080215", "信息科学与工程学院", "软件工程"));
        userRepository.save(user("T1001", "123456", "李华", "teacher", "T1001", "信息科学与工程学院", "副教授"));
        userRepository.save(user("T1002", "123456", "陈立", "teacher", "T1002", "信息科学与工程学院", "教授"));
        userRepository.save(user("admin", "123456", "教务管理员", "admin", "A0001", "教务处", "系统管理员"));
        log.info("已初始化演示账号：学生 2022080101 / 教师 T1001 / 管理员 admin，初始密码均为 123456");
    }

    private UserEntity user(String username, String rawPassword, String realName, String role, String userNo, String college, String extra) {
        UserEntity u = new UserEntity();
        u.setUsername(username);
        u.setPasswordHash(encoder.encode(rawPassword));
        u.setRealName(realName);
        u.setRole(role);
        u.setUserNo(userNo);
        u.setCollege(college);
        u.setExtra(extra);
        u.setEnabled(true);
        return u;
    }
}