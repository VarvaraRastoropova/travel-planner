package ru.travelplanner.grpc

import io.grpc.BindableService
import io.grpc.Server
import io.grpc.ServerBuilder
import org.springframework.context.SmartLifecycle
import java.util.concurrent.TimeUnit

class GrpcServerLifecycle(private val port: Int, private val services: List<BindableService>) : SmartLifecycle {
    private var server: Server? = null
    private var keepAlive: Thread? = null

    val actualPort: Int get() = requireNotNull(server).port

    override fun start() {
        val builder = ServerBuilder.forPort(port)
        services.forEach { builder.addService(it) }
        val current = builder.build().start()
        server = current
        keepAlive = Thread({ current.awaitTermination() }, "grpc-server").apply {
            isDaemon = false
            start()
        }
    }

    override fun isRunning(): Boolean = server?.isShutdown == false

    override fun stop() {
        val current = server ?: return
        current.shutdown()
        if (!current.awaitTermination(50, TimeUnit.SECONDS)) {
            current.shutdownNow()
            current.awaitTermination(5, TimeUnit.SECONDS)
        }
        keepAlive?.join(5000)
    }

    override fun stop(callback: Runnable) {
        try {
            stop()
        } finally {
            callback.run()
        }
    }
}
