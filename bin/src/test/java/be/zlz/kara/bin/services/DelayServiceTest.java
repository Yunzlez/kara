package be.zlz.kara.bin.services;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.Semaphore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The number of simultaneous delays must stay capped, whatever way a delay ends. Needs no database. */
class DelayServiceTest {

    private final Semaphore semaphore = new Semaphore(1);

    private final DelayService service = service(semaphore);

    @Test
    void finishedDelayReturnsItsSlot() {
        assertTrue(service.delay(1));
        assertEquals(1, semaphore.availablePermits());
    }

    @Test
    void rejectedDelayDoesNotAddASlot() throws Exception {
        semaphore.acquire(); // all slots in use
        assertFalse(service.delay(1));
        assertFalse(service.delay(1));
        assertEquals(0, semaphore.availablePermits());
    }

    @Test
    void interruptedWhileWaitingDoesNotAddASlot() throws Exception {
        semaphore.acquire();
        Thread.currentThread().interrupt();
        assertFalse(service.delay(1));
        assertEquals(0, semaphore.availablePermits());
    }

    @Test
    void interruptedWhileDelayingReturnsItsSlot() throws Exception {
        Thread worker = new Thread(() -> service.delay(5000));
        worker.start();
        while (semaphore.availablePermits() == 1) {
            Thread.sleep(5);
        }
        worker.interrupt();
        worker.join(2000);
        assertEquals(1, semaphore.availablePermits());
    }

    @Test
    void tooLongDelayDoesNotTouchTheSlots() {
        assertThrows(IllegalArgumentException.class, () -> service.delay(8001));
        assertEquals(1, semaphore.availablePermits());
    }

    private static DelayService service(Semaphore semaphore) {
        DelayService service = new DelayService();
        ReflectionTestUtils.setField(service, "maxMs", 8000);
        ReflectionTestUtils.setField(service, "delaySemaphore", semaphore);
        return service;
    }
}
