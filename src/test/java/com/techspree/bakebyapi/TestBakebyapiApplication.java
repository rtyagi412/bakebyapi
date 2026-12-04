package com.techspree.bakebyapi;

import org.springframework.boot.SpringApplication;

public class TestBakebyapiApplication {

  public static void main(String[] args) {
    SpringApplication.from(BakebyapiApplication::main)
        .with(TestcontainersConfiguration.class)
        .run(args);
  }
}
