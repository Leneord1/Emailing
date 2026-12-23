package app.sentinel.application.event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class EventBus {
    private final List<Consumer<AppEvent>> listeners = new CopyOnWriteArrayList<>();

    public void subscribe(Consumer<AppEvent> listener) {
        listeners.add(listener);
    }

    public void publish(AppEvent event) {
        for (Consumer<AppEvent> listener : listeners) {
            listener.accept(event);
        }
    }
}
