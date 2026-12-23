import com.meng.mengorderservice.controller.*;
import com.meng.mengorderservice.service.impl.AppointmentServiceImpl;
import com.meng.mengorderservice.domain.entity.*;
import com.meng.mengorderservice.service.NotificationHelper;
import com.meng.mengcommondomain.domain.R;
import com.meng.menghouseapi.domain.dto.*;
import com.meng.menghouseapi.domain.vo.HouseListItemVO;
import com.meng.mengchatservice.chat.domain.ChatUser;
import com.meng.mengchatservice.chat.domain.entity.ChatSession;
import com.meng.mengchatservice.chat.service.impl.ChatServiceImpl;
import com.meng.mengportalservice.user.entity.dto.UserDTO;
import com.meng.mengportalservice.home.service.impl.HomeServiceImpl;
import com.meng.mengcommonredis.service.RedisService;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.concurrent.TimeUnit;
import com.meng.mengadminapi.appuser.domain.vo.AppUserVo;
import org.springframework.beans.BeanUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public class RentalCheck {
    static int failures;
    static class NoCache extends RedisService {
        public <T> T getCacheObject(String key, TypeReference<T> type) {return null;}
        public <T> void setCacheObject(String key,T value,long timeout,TimeUnit unit) {}
    }
    static void inject(Object obj, String field, Object value) throws Exception {
        var f = obj.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(obj, value);
    }
    static void fake(Object obj, String name, InvocationHandler handler) throws Exception {
        var type = obj.getClass().getDeclaredField(name).getType();
        inject(obj, name, Proxy.newProxyInstance(type.getClassLoader(), new Class[]{type}, handler));
    }
    static class Silent extends NotificationHelper {
        public void send(Long a, String b, Long c, String d, String e) {}
    }
    static void check(String title, boolean passed) {
        if(!passed) failures++;
        System.out.println((passed ? "PASS " : "FAIL ") + title);
    }
    public static void main(String[] args) throws Exception {
        var json = Jackson2ObjectMapperBuilder.json().build();
        for (String sep: List.of("T"," ")) {
            var value = "2030-05-01"+sep+"10:00:00";
            try {
                json.readValue("{\"appointTime\":\""+value+"\"}", AppointmentController.CreateReq.class);
                check("Spring JSON time " + value, true);
            } catch(com.fasterxml.jackson.core.JsonProcessingException ex) {
                check("Spring JSON time " + value + " " + ex.getClass().getSimpleName(), false);
            }
        }
        TransactionSynchronizationManager.initSynchronization();
        var h = new HouseInfoDTO();
        h.setId(1L);
        h.setPrice(new BigDecimal("3000.00"));
        h.setStatus("UP");
        var orders = new HashMap<Long,RentalOrder>();
        var bills = new ArrayList<RentalBill>();
        var controller = new OrderController();
        inject(controller, "notificationHelper", new Silent());
        fake(controller, "orderMapper", (obj,method,a) -> {
            if (method.getName().equals("selectForUpdate")) return orders.get(a[0]);
            if (method.getName().equals("selectCount")) {
                return orders.values().stream().filter(o->h.getId().equals(o.getHouseId()) && "ACTIVE".equals(o.getStatus())).count();
            }
            if (method.getName().equals("updateHouseStatus")) {
                if (!h.getId().equals(a[0]) || !h.getStatus().equals(a[1])) return 0;
                h.setStatus((String)a[2]);
                return 1;
            }
            var order = (RentalOrder)a[0];
            if (order.getId()==null) order.setId((long) orders.size()+1);
            orders.put(order.getId(), order);
            return 1;
        });
        fake(controller, "billMapper", (obj,method,a) -> {bills.add((RentalBill)a[0]);return 1;});
        InvocationHandler houseClient = (obj,method,a) -> {
            if (method.getName().equals("getHouseInfo")) return R.ok(h);
            if (!method.getName().equals("evictHouseCache")) throw new AssertionError(method);
            return R.ok(true);
        };
        fake(controller,"houseFeignClient", houseClient);
        var req = new OrderController.CreateOrderReq();
        req.setHouseId(1L);
        req.setTenantId(11L);
        req.setLeaseMonths(2);
        var first = controller.create(req).getData();
        req.setTenantId(12L);
        var second = controller.create(req).getData();
        controller.pay(first.getId());
        check("First payment: two bills, first includes deposit", bills.size()==2 &&
            bills.get(0).getAmount().compareTo(new BigDecimal("6000"))==0 &&
            "RENTING".equals(h.getStatus()));
        try {controller.pay(second.getId());} catch (com.meng.mengcommondomain.exception.ServiceException ignored) {}
        long active = orders.values().stream().filter(o->"ACTIVE".equals(o.getStatus())).count();
        check("Only one active lease for same house and dates, observed "+active, active==1);

        h.setId(2L);h.setStatus("UP");req.setHouseId(2L);
        var third = controller.create(req).getData();
        h.setStatus("DOWN");
        try {
            check("Do not report success when house update rejected", !Boolean.TRUE.equals(controller.pay(third.getId()).getData()));
        } catch (com.meng.mengcommondomain.exception.ServiceException ex) {
            check("Rejected house update leaves order and bills untouched",
                "PENDING_PAY".equals(third.getStatus()) && bills.size()==2);
        }
        h.setStatus("UP");
        req.setDeposit(new BigDecimal("-1"));
        try {
            var invalid = controller.create(req).getData();
            check("Reject negative deposit",invalid==null || invalid.getDeposit().signum()>=0);
        } catch (com.meng.mengcommondomain.exception.ServiceException ex) {check("Reject negative deposit",true);}

        var ac = new AppointmentController();
        inject(ac,"notificationHelper", new Silent());
        var visits = new ArrayList<HouseAppointment>();
        var appointments = new AppointmentServiceImpl();
        inject(ac, "appointmentService", appointments);
        inject(appointments, "notificationHelper", new Silent());
        InvocationHandler visitMapper = (obj,m,a)->{
            if (m.getName().equals("lockTenant")) return a[0];
            if (m.getName().equals("selectHouseForUpdate")) return h;
            if (m.getName().equals("selectById")) return visits.get(0);
            if (m.getName().equals("selectCount")) {
                return visits.stream().filter(v->Set.of("PENDING","CONFIRMED").contains(v.getStatus())).count();
            }
            if (m.getName().equals("updateStatus")) {
                if (!visits.get(0).getStatus().equals(a[1])) return 0;
                visits.get(0).setStatus((String)a[2]);
            }
            if (m.getName().equals("insert")) {
                var r=(HouseAppointment)a[0];r.setId(1L);visits.add(r);
            }
            return 1;
        };
        fake(ac, "appointmentMapper", visitMapper);
        fake(appointments, "appointmentMapper", visitMapper);
        h.setStatus("DOWN");
        var appointment = new AppointmentController.CreateReq();
        appointment.setHouseId(2L);appointment.setUserId(22L);
        appointment.setAppointTime(LocalDateTime.now().plusDays(1));
        try {ac.create(appointment);}catch(com.meng.mengcommondomain.exception.ServiceException ignored){}
        check("Do not book a downlisted house",visits.isEmpty());
        visits.clear(); h.setStatus("UP");
        appointment.setAppointTime(LocalDateTime.now().minusDays(1));
        try {ac.create(appointment);}catch(com.meng.mengcommondomain.exception.ServiceException ignored){}
        check("Do not create past visits",visits.isEmpty());
        visits.clear();
        appointment.setAppointTime(LocalDateTime.now().plusDays(1));
        ac.create(appointment);
        try {ac.create(appointment);}catch(com.meng.mengcommondomain.exception.ServiceException ignored){}
        check("No duplicate booking for same tenant, property and time",visits.size()==1);
        var change = new AppointmentController.StatusReq();
        change.setId(1L);change.setStatus("CANCELLED");ac.updateStatus(change);
        change.setStatus("CONFIRMED");
        try {ac.updateStatus(change);}catch(com.meng.mengcommondomain.exception.ServiceException ignored){}
        check("Cancelled visit stays cancelled","CANCELLED".equals(visits.get(0).getStatus()));

        ac.create(appointment);
        check("Rebook after cancellation",visits.size()==2);
        var profile = new AppUserVo();profile.setNickName("New");
        var u = new UserDTO();u.setUserName("Old");
        BeanUtils.copyProperties(profile,u);
        check("Profile reflects latest nickname","New".equals(u.convertToVO().getNickName()));
        var chat = new ChatServiceImpl();
        var session = new ChatSession();
        session.setUserId(11L);
        session.setTargetId(30L);
        fake(chat,"chatSessionMapper",(obj,m,a)->session);
        inject(chat,"redisService",new NoCache());
        var pageSizes = new ArrayList<Long>();
        fake(chat,"chatMessageMapper",(obj,m,a)->{
            Page<?> p=(Page<?>)a[0];pageSizes.add(p.getSize());
            return p;
        });
        for(int size:new int[]{30,60,90,120}) {
            chat.listMessages(1L,1,size,new ChatUser(11L,"app"));
        }
        check("Chat increasing page sizes 30/60/90/120 do not shrink results: "+pageSizes,
            pageSizes.get(3)>=pageSizes.get(2));
        var home = new HomeServiceImpl();
        fake(home,"houseFeignClient",(obj,m,a)->R.fail("upstream unavailable"));
        try {
            var result = home.searchHouses(new HouseSearchReqDTO());
            check("Search failure distinguishable from no matches",result==null||result.getTotals()!=0);
        } catch (com.meng.mengcommondomain.exception.ServiceException ex) {
            check("Search failure propagated",true);
        }
        fake(home,"houseFeignClient",(obj,m,a)->{
            var page = new com.meng.mengcommondomain.domain.vo.BasePageVO<HouseListItemVO>();
            page.setTotals(0);page.setList(List.of());
            return R.ok(page);
        });
        check("Empty search is a valid response", home.searchHouses(new HouseSearchReqDTO()).getTotals()==0);
        TransactionSynchronizationManager.clearSynchronization();
        System.out.println("Failed checks: "+failures);
        if(failures>0) System.exit(1);
    }
}
