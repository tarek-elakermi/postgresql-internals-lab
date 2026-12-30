package com.lab.postgres.strategy;


import org.springframework.stereotype.Component;

@Component
public interface RunLabExperiment {
    void run() throws Exception;
}
