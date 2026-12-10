//FIRST MAKE SURE THAT THE SQL SERVER IS RUNNING
//THEN U MAY RUN THIS
//TEST BY IMPORTING THE POSTMAN FILE INTO POSTMAN AND RUNNING THE CALLS

package com.gameflix.userservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class GameflixUserServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(GameflixUserServiceApplication.class, args);
    }
}
