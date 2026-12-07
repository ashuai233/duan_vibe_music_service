package cn.edu.ncwu.duanvibemusic;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@EnableCaching
@SpringBootApplication
public class DuanVibeMusicApplication {

    public static void main(String[] args) {
        SpringApplication.run(DuanVibeMusicApplication.class, args);
    }

}
