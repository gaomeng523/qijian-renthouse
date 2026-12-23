import com.meng.mengorderservice.service.impl.AppointmentServiceImpl;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.meng.mengchatapi.domain.dto.ChatSendMsgReqDTO;
import com.meng.mengchatservice.chat.domain.ChatUser;
import com.meng.mengchatservice.chat.mapper.*;
import com.meng.mengchatservice.chat.service.impl.ChatServiceImpl;
import com.meng.mengchatservice.websocket.ChatSessionManager;
import com.meng.mengcommondomain.domain.R;
import com.meng.mengcommondomain.exception.ServiceException;
import com.meng.mengcommonredis.service.RedisService;
import com.meng.menghouseapi.domain.dto.HouseStatusReqDTO;
import com.meng.menghouseapi.feign.HouseFeignClient;
import com.meng.menghouseservice.house.mapper.HouseMapper;
import com.meng.menghouseservice.house.service.impl.HouseServiceImpl;
import com.meng.mengorderservice.controller.*;
import com.meng.mengorderservice.mapper.*;
import com.meng.mengorderservice.service.NotificationHelper;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

public class ConcurrentCheck {
    static JdbcTemplate db;
    static TransactionTemplate tx;
    static void inject(Object obj, String name, Object bean) throws Exception {
        var f = obj.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(obj, bean);
    }
    static void check(String title, boolean pass) {
        if (!pass) throw new AssertionError(title);
        System.out.println("PASS " + title);
    }
    static int count(String sql) {
        return db.queryForObject("SELECT COUNT(*) FROM " + sql, Integer.class);
    }
    static boolean attempt(Runnable op) {
        try {
            tx.executeWithoutResult(t -> op.run());
            return true;
        } catch (ServiceException expected) {
            return false;
        }
    }
    static int race(Runnable... operations) throws Exception {
        var pool = Executors.newFixedThreadPool(operations.length);
        try {
            var start = new CyclicBarrier(operations.length);
            var results = new ArrayList<Future<Boolean>>();
            for (Runnable op : operations) {
                results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return attempt(op);
                }));
            }
            int ok = 0;
            for (var f : results) if (f.get(20, TimeUnit.SECONDS)) ok++;
            return ok;
        } finally {
            pool.shutdownNow();
        }
    }
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(args[0]);
        var ds = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:" + port + "/rental_checks?useSSL=false", "root", "");
        db = new JdbcTemplate(ds);
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        var config = new MybatisConfiguration();
        config.setMapUnderscoreToCamelCase(true);
        for (var type : List.of(RentalOrderMapper.class, RentalBillMapper.class, HouseAppointmentMapper.class,
                HouseMapper.class, ChatSessionMapper.class, ChatMessageMapper.class)) config.addMapper(type);
        var factory = new MybatisSqlSessionFactoryBean();
        factory.setConfiguration(config);
        factory.setDataSource(ds);
        var session = new SqlSessionTemplate(factory.getObject());
        var order = new OrderController();
        var bill = new BillController();
        var visit = new AppointmentController();
        var appointments = new AppointmentServiceImpl();
        inject(visit, "appointmentService", appointments);
        inject(appointments, "appointmentMapper", session.getMapper(HouseAppointmentMapper.class));
        var house = new HouseServiceImpl();
        var chat = new ChatServiceImpl();
        var silent = new NotificationHelper() {
            public void send(Long userId, String type, Long id, String title, String content) {}
        };
        for (Object c : List.of(order, bill, visit, appointments)) inject(c, "notificationHelper", silent);
        for (Object c : List.of(order, bill)) {
            inject(c, "orderMapper", session.getMapper(RentalOrderMapper.class));
            inject(c, "billMapper", session.getMapper(RentalBillMapper.class));
        }
        inject(visit, "appointmentMapper", session.getMapper(HouseAppointmentMapper.class));
        inject(house, "houseMapper", session.getMapper(HouseMapper.class));
        inject(order, "houseFeignClient", Proxy.newProxyInstance(HouseFeignClient.class.getClassLoader(),
                new Class[]{HouseFeignClient.class}, (obj, m, a) -> {
                    if (m.getName().equals("getHouseInfo")) return R.ok(house.getHouseInfo((Long)a[0]));
                    if (m.getName().equals("evictHouseCache")) return R.ok(true);
                    throw new AssertionError(m);
                }));
        for (long i=1; i<=5; i++)
            db.update("INSERT INTO house (id,title,price,landlord_id) VALUES (?, 'room', 3000, 30)", i);

        var req = new OrderController.CreateOrderReq();
        req.setLeaseMonths(3);
        req.setHouseId(1L);
        req.setTenantId(11L);
        var a = order.create(req).getData().getId();
        req.setTenantId(12L);
        var b = order.create(req).getData().getId();
        int won = race(() -> order.pay(a), () -> order.pay(b), () -> order.pay(a), () -> order.pay(b));
        check("Concurrent payment: one lease, three bills", won == 1 && count("rental_bill")==3
                && count("rental_order WHERE status='ACTIVE'")==1 && count("house WHERE status='RENTING'")==1);
        db.update("UPDATE house SET status='UP' WHERE id=1");
        long loser = db.queryForObject("SELECT id FROM rental_order WHERE status='PENDING_PAY'", Long.class);
        check("Old inconsistent listing cannot create a second lease", !attempt(() -> order.pay(loser))
                && count("rental_order WHERE status='ACTIVE'")==1 && count("rental_bill")==3);
        db.update("UPDATE house SET status='RENTING' WHERE id=1");
        var status = new HouseStatusReqDTO();
        status.setId(1L);
        status.setStatus("UP");
        check("Active lease cannot be overwritten by relisting or deletion",
                !attempt(() -> house.updateStatus(status)) && !attempt(() -> house.deleteHouse(1L)));
        long winner = db.queryForObject("SELECT id FROM rental_order WHERE status='ACTIVE'", Long.class);
        long period = db.queryForObject("SELECT id FROM rental_bill WHERE period_no=2", Long.class);
        check("Only one payment per bill", race(() -> bill.pay(period), () -> bill.pay(period))==1);
        long last = db.queryForObject("SELECT id FROM rental_bill WHERE period_no=3", Long.class);
        int paidOrCancelled = race(() -> bill.pay(last), () -> order.terminate(winner));
        check("Bill payment vs termination", count("rental_order WHERE status='TERMINATED'")==1
                && count("house WHERE id=1 AND status='UP'")==1 && count("rental_bill WHERE status='UNPAID'")==0
                && count("rental_bill WHERE period_no=3 AND status='PAID'")==paidOrCancelled-1);
        req.setHouseId(2L);
        long c = order.create(req).getData().getId();
        check("Payment vs cancellation", race(() -> order.cancel(c), () -> order.pay(c))==1
                && count("rental_bill WHERE house_id=2")==3*count("rental_order WHERE house_id=2 AND status='ACTIVE'"));
        req.setHouseId(3L);
        long d = order.create(req).getData().getId();
        db.execute("CREATE TRIGGER reject_second BEFORE INSERT ON rental_bill FOR EACH ROW " +
                "BEGIN IF NEW.house_id=3 AND NEW.period_no=2 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='rollback_check'; END IF; END");
        boolean failed = false;
        try { attempt(() -> order.pay(d)); }
        catch (RuntimeException ex) {
            if (!ex.getMessage().contains("rollback_check")) throw ex;
            failed = true;
        }
        check("Failure on second bill rolls back first bill, house and order", failed &&
                count("rental_bill WHERE house_id=3")==0 && count("house WHERE id=3 AND status='UP'")==1
                && count("rental_order WHERE house_id=3 AND status='PENDING_PAY'")==1);

        // 预约服务先锁定租客，临时库只需提供参与测试的主键。
        db.execute("CREATE TABLE app_user (id BIGINT PRIMARY KEY) ENGINE=InnoDB");
        db.update("INSERT INTO app_user (id) VALUES (11)");
        var r = new AppointmentController.CreateReq();
        r.setUserId(11L);
        r.setHouseId(4L);
        r.setAppointTime(LocalDateTime.now().plusDays(1));
        Runnable book = () -> visit.create(r);
        check("Concurrent bookings deduplicated", race(book,book,book,book)==1 &&
                count("house_appointment WHERE landlord_id=30 AND status='PENDING'")==1);
        var change = new AppointmentController.StatusReq();
        change.setId(db.queryForObject("SELECT id FROM house_appointment",Long.class));
        change.setStatus("CANCELLED");
        check("Cancellation frees slot",attempt(() -> visit.updateStatus(change)) && attempt(book));
        change.setStatus("CONFIRMED");
        check("Cancelled appointment cannot be confirmed", !attempt(() -> visit.updateStatus(change)));

        inject(chat, "chatSessionMapper", session.getMapper(ChatSessionMapper.class));
        inject(chat, "chatMessageMapper", session.getMapper(ChatMessageMapper.class));
        inject(chat, "objectMapper", new ObjectMapper().findAndRegisterModules());
        inject(chat, "redisService", new RedisService() {
            public boolean deleteObject(String key) { return true; }
        });
        inject(chat, "sessionManager", new ChatSessionManager() {
            public boolean isOnlineLocal(String userKey) { return true; }
            public boolean sendToUser(String userKey, String payload) { return true; }
        });
        db.update("INSERT INTO chat_session (id,user_id,target_id) VALUES (1,11,30)");
        var msg = new ChatSendMsgReqDTO();
        msg.setSessionId(1L); msg.setSenderId(11L); msg.setReceiverId(30L); msg.setContent("hello");
        Runnable send = () -> chat.sendMessageAndPush(msg,new ChatUser(11L,"app"));
        check("Parallel sends preserve unread counts", race(send,send,send,send)==4 &&
                count("chat_session WHERE unread_target=4 AND unread_user=0")==1);
        long seen = db.queryForObject("SELECT MAX(id) FROM chat_message",Long.class);
        check("Read only through displayed message",race(send, () -> chat.markAsRead(1L,new ChatUser(30L,"sys"),seen))==2 &&
                count("chat_session WHERE unread_target=1")==1 && count("chat_message WHERE is_read=0")==1);

        db.update("INSERT INTO chat_session (id,user_id,target_id) VALUES (2,11,11),(3,30,11)");
        var tenant = new ChatUser(11L,"app");
        var operator = new ChatUser(11L,"sys");
        var both = new ChatSendMsgReqDTO();
        both.setSessionId(2L); both.setSenderId(11L); both.setReceiverId(11L); both.setContent("test");
        Runnable ask = () -> chat.sendMessageAndPush(both,tenant);
        Runnable reply = () -> chat.sendMessageAndPush(both,operator);
        check("Equal IDs keep separate session lists", chat.listSessions(tenant).size()==2 &&
                chat.listSessions(tenant).stream().allMatch(s -> s.getUserId()==11L) &&
                chat.listSessions(operator).size()==2 &&
                chat.listSessions(operator).stream().allMatch(s -> s.getTargetId()==11L));
        check("Equal IDs preserve both unread counts",race(ask,reply,ask,reply)==4 &&
                count("chat_session WHERE id=2 AND unread_user=2 AND unread_target=2")==1);
        check("Reading as tenant preserves operator messages",attempt(() -> chat.markAsRead(2L,tenant,null)) &&
                count("chat_message WHERE session_id=2 AND sender_from='app' AND is_read=0")==2 &&
                count("chat_session WHERE id=2 AND unread_user=0 AND unread_target=2")==1);
        check("Reading as operator clears only incoming messages",attempt(() -> chat.markAsRead(2L,operator,null)) &&
                count("chat_message WHERE session_id=2 AND is_read=1")==4 &&
                count("chat_session WHERE id=2 AND unread_user=0 AND unread_target=0")==1);
    }
}
