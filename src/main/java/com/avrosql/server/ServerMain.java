package com.avrosql.server;

import com.avrosql.service.StubQueryService;

// Composition root: the one place that picks the QueryService. Swap the stub here when the Executor exists.
public final class ServerMain {

    private ServerMain() {
    }

    public static void main(String[] args) {
        ServerConfig config = ServerConfig.fromEnv(System.getenv());
        QueryServer.create(new StubQueryService()).start(config.port());
    }
}
