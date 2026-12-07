package cn.z201.example.spring.lucene.lucene;

import cn.z201.example.spring.lucene.AppApplication;
import cn.z201.example.spring.lucene.AppController;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.junit.jupiter.api.Assertions.*;

@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("dev")
public class SpringBootLuceneContainerTCase {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private AppController appController;

    @Test
    public void contextLoads_ok() {
        assertNotNull(applicationContext, "Spring Context 应启动成功");
        assertNotNull(appController, "AppController Bean 应被 @RestController 自动装配");
    }

}