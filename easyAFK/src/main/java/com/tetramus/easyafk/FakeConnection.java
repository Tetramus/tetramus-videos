package com.tetramus.easyafk;

import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.jspecify.annotations.Nullable;

/** A connection with nobody on the other end: every packet counts as sent and is dropped. */
class FakeConnection extends Connection {
    FakeConnection() {
        super(PacketFlow.SERVERBOUND);
        // Registering as a handler makes Connection pick up the channel, which vanilla and Forge dereference.
        new EmbeddedChannel(this);
    }

    @Override
    public void send(Packet<?> packet, @Nullable ChannelFutureListener listener, boolean flush) {
        // Kicks and server shutdown close the connection from this callback.
        if (listener != null) {
            channel().newSucceededFuture().addListener(listener);
        }
    }
}
