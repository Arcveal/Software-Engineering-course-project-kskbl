package edu.whu.tests.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.whu.library.notification.LegacySmsClient;
import edu.whu.library.notification.NotificationDeliveryException;
import edu.whu.library.notification.SmsNoticeAdapter;
import java.util.List;
import org.junit.jupiter.api.Test;

/** T17/L08：短信适配器的成功调用与失败映射。 */
class SmsNoticeAdapterTest {

    @Test
    void t17_adapterDelegatesPhoneAndMessageToLegacyClientOnce() {
        LegacySmsClient client = LegacySmsClient.returning(true);
        SmsNoticeAdapter adapter = new SmsNoticeAdapter(client);

        adapter.send("13800000001", "借阅成功:图书=B-001");

        assertEquals(
                List.of(new LegacySmsClient.SmsCall("13800000001", "借阅成功:图书=B-001")),
                client.calls());
    }

    @Test
    void l08_falseIsMappedToAnExplicitDeliveryException() {
        LegacySmsClient client = LegacySmsClient.returning(false);
        SmsNoticeAdapter adapter = new SmsNoticeAdapter(client);

        NotificationDeliveryException error = assertThrows(
                NotificationDeliveryException.class,
                () -> adapter.send("13800000001", "借阅成功:图书=B-001"));

        assertTrue(error.getMessage().contains("13800000001"));
        assertEquals(
                List.of(new LegacySmsClient.SmsCall("13800000001", "借阅成功:图书=B-001")),
                client.calls());
    }
}
