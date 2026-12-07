package cn.z201.example.spring.test.mock;

import cn.z201.example.spring.test.mock.AppApplication;
import lombok.extern.slf4j.Slf4j;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import cn.z201.example.test.support.BaseMiddlewareTCase;
import cn.z201.example.test.support.Middleware;

@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("dev")
public class SpringBootTestMockMiddlewareTCase extends BaseMiddlewareTCase {

    @Autowired
    private ApplicationContext applicationContext;

    
    @Test
    public void testContext() {
        Assertions.assertThat(applicationContext).isNotNull();
    }

}