package journeys;

import fake.Network;
import org.moqui.mrcode.StoryAttempts;
import static journeys.Journey.check;
import static journeys.Journey.same;

public final class StoryReplay {
    public static final Journey.Step[] STEPS = {
        new Journey.Step("connect Check status, revoke while checking", "connect"),
        new Journey.Step("draft Local write completes before its span", "draft"),
        new Journey.Step("cancel Cancel a picker", "cancel"),
    };
    static void connect() {
        Network network = Code.network();
        Phone phone = new Phone().open();
        network.descriptor = new String[]{"403", ""};
        Code.submit(phone, Code.WORKBENCH);
        phone.settle();
        same("",StoryAttempts.preview(),"off");
        StoryAttempts.enable(true);
        for (String status : new String[]{"403","500","404"}) {
            network.descriptor = new String[]{status, ""};
            Code.submit(phone, Code.WORKBENCH);
            phone.settle();
        }
        String events=StoryAttempts.preview();
        check(events.contains("denied") && events.contains("server_5xx") && events.contains("incompatible"),events);
        check(StoryAttempts.summary().contains("ConnectServer · failed") && !StoryAttempts.summary().contains("moqui."), "summary");
        check(!events.contains(Code.HOST), "no address");
        network.hold();
        Code.submit(phone, Code.WORKBENCH);
        StoryAttempts.enable(false);
        StoryAttempts.enable(true);
        network.release();
        phone.settle();
        same("",StoryAttempts.preview(),"stale check");
    }
    static void draft() {
        Code.network();
        StoryAttempts.enable(true);
        Phone phone = new Phone().open();
        phone.tap("Offline draft");
        phone.type("example private input");
        same("",StoryAttempts.preview(),"no optimistic success");
        phone.tap("Save");
        phone.settle();
        String events = StoryAttempts.preview();
        check(events.contains("DraftOffline/adtxt") && events.contains("outcome=ok"),events);
        check(!events.contains("private"),"no draft text");
        StoryAttempts.enable(false);
        same("",StoryAttempts.preview(),"clear");
    }
    static void cancel() {
        Code.network();
        StoryAttempts.enable(true);
        Phone p = new Phone().open();
        p.tap("Open project").tap("Inspect a folder").tap("Choose folder");
        Object[] launch = p.device.launches.remove(0);
        p.app.journeyResult((Integer) launch[1], android.app.Activity.RESULT_CANCELED, null);
        p.settle();
        check(StoryAttempts.preview().contains("picker_cancelled"),"picker");
    }
}
