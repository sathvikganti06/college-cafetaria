package com.college.cafetaria.web;

import com.college.cafetaria.data.DB;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.*;
import java.util.*;

@WebServlet(urlPatterns={"/app","/admin"})
public class AppServlet extends HttpServlet {
    private static final String PAGE = "/index.jsp";
    @SuppressWarnings("unchecked") private Map<Long,Integer> cart(HttpSession s) {
        Map<Long,Integer> c=(Map<Long,Integer>)s.getAttribute("cart");
        if(c==null){c=new LinkedHashMap<>();s.setAttribute("cart",c);} return c;
    }
    private void flash(HttpSession s,String message){s.setAttribute("flash",message);}
    private void go(HttpServletResponse r,String path)throws IOException{r.sendRedirect(path);}
    private String hash(String salt,String value)throws Exception {
        byte[] b=MessageDigest.getInstance("SHA-256").digest((salt+":"+value).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder out=new StringBuilder(); for(byte x:b)out.append(String.format("%02x",x)); return out.toString();
    }
    private String newSalt(){byte[] b=new byte[16];new SecureRandom().nextBytes(b);StringBuilder out=new StringBuilder();for(byte x:b)out.append(String.format("%02x",x));return out.toString();}
    private boolean signedIn(HttpSession s){return s.getAttribute("userId")!=null;}
    private boolean admin(HttpSession s){return "ADMIN".equals(s.getAttribute("role"));}

    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res)throws ServletException,IOException {
        HttpSession session=req.getSession(); String action="/admin".equals(req.getServletPath())?"admin":Optional.ofNullable(req.getParameter("view")).orElse("menu"); if("admin".equals(action)&&!admin(session)){flash(session,"Sign in with an administrator account to open the dashboard.");go(res,"app?view=login");return;}
        Map<Long,Integer> currentCart=cart(session); String savedTime=(String)session.getAttribute("pickupTime"); if(savedTime==null)savedTime="09:00"; session.setAttribute("openingTime",session.getAttribute("openingTime")==null?"07:00":session.getAttribute("openingTime")); session.setAttribute("closingTime",session.getAttribute("closingTime")==null?"18:00":session.getAttribute("closingTime")); req.setAttribute("pickupTime",savedTime); req.setAttribute("pickupPeriod",java.time.LocalTime.parse(savedTime).getHour()>=12?"PM":"AM"); req.setAttribute("openingTime",session.getAttribute("openingTime")); req.setAttribute("closingTime",session.getAttribute("closingTime")); List<Map<String,Object>> menuItems=fallbackMenu(); List<Map<String,Object>> rows=fallbackCartRows(currentCart);
        req.setAttribute("categories",List.of("Breakfast","Lunch","Snacks"));req.setAttribute("cartCount",currentCart.values().stream().mapToInt(Integer::intValue).sum());
        req.setAttribute("items",menuItems);req.setAttribute("cartRows",rows);req.setAttribute("subtotal",rows.stream().map(x->(BigDecimal)x.get("lineTotal")).reduce(BigDecimal.ZERO,BigDecimal::add));
        try(Connection c=DB.getConnection()){
            menuItems=items(c,false);req.setAttribute("items",menuItems);rows=cartRows(c,currentCart);req.setAttribute("cartRows",rows);req.setAttribute("subtotal",rows.stream().map(x->(BigDecimal)x.get("lineTotal")).reduce(BigDecimal.ZERO,BigDecimal::add));Map<String,String> businessHours=businessHours(c);session.setAttribute("openingTime",businessHours.get("openingTime"));session.setAttribute("closingTime",businessHours.get("closingTime"));req.setAttribute("openingTime",businessHours.get("openingTime"));req.setAttribute("closingTime",businessHours.get("closingTime"));if(!validPickupTime(savedTime,businessHours.get("openingTime"),businessHours.get("closingTime"))){savedTime=businessHours.get("openingTime");session.setAttribute("pickupTime",savedTime);req.setAttribute("pickupTime",savedTime);req.setAttribute("pickupPeriod",java.time.LocalTime.parse(savedTime).getHour()>=12?"PM":"AM");}
            if("admin".equals(action)&&admin(session)){req.setAttribute("orders",orders(c));req.setAttribute("items",items(c,true));req.setAttribute("adminStats",adminStats(c));req.setAttribute("salesDays",salesDays(c));req.setAttribute("popularItems",popularItems(c));String edit=req.getParameter("edit");if(edit!=null)for(Map<String,Object> item:items(c,true))if(String.valueOf(item.get("id")).equals(edit)){req.setAttribute("editing",item);break;}}
            if("confirmation".equals(action))req.setAttribute("orderToken",session.getAttribute("lastOrderToken"));
        }catch(Exception e){getServletContext().log("Unable to load cafeteria data from the database",e);req.setAttribute("dbError","Database features are offline. Import database/schema.sql and set CAFETERIA_DB_URL, CAFETERIA_DB_USER, and CAFETERIA_DB_PASSWORD. The sample menu and cart preview still work.");}
        req.setAttribute("view",action);req.getRequestDispatcher(PAGE).forward(req,res);
    }
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res)throws ServletException,IOException {
        req.setCharacterEncoding("UTF-8"); HttpSession s=req.getSession(); String action=req.getParameter("action");
        try {
            if("register".equals(action)){
                String name=req.getParameter("fullName"),roll=req.getParameter("rollNo"),email=req.getParameter("email"),password=req.getParameter("password");
                if(name==null||roll==null||email==null||password==null||name.isBlank()||roll.isBlank()||email.isBlank()||password.length()<6)throw new IllegalArgumentException("Fill in every field. Passwords need at least 6 characters.");
                String salt=newSalt();
                try(Connection c=DB.getConnection();PreparedStatement p=c.prepareStatement("INSERT INTO users(full_name,roll_no,email,password_salt,password_hash) VALUES(?,?,?,?,?)")){
                    p.setString(1,name.trim());p.setString(2,roll.trim());p.setString(3,email.trim().toLowerCase());p.setString(4,salt);p.setString(5,hash(salt,password));p.executeUpdate();
                } flash(s,"Account created. Sign in to start your order.");go(res,"app?view=login");return;
            }
            if("login".equals(action)){
                try(Connection c=DB.getConnection();PreparedStatement p=c.prepareStatement("SELECT id,full_name,email,role,password_salt,password_hash FROM users WHERE LOWER(email)=? OR UPPER(roll_no)=?")){
                    String loginName=req.getParameter("email").trim();p.setString(1,loginName.toLowerCase());p.setString(2,loginName.toUpperCase());
                    try(ResultSet rs=p.executeQuery()){
                        if(!rs.next()||!MessageDigest.isEqual(hash(rs.getString("password_salt"),req.getParameter("password")).getBytes(java.nio.charset.StandardCharsets.UTF_8),rs.getString("password_hash").getBytes(java.nio.charset.StandardCharsets.UTF_8)))throw new IllegalArgumentException("Username/email or password did not match.");
                        req.changeSessionId();s.setAttribute("userId",rs.getLong("id"));s.setAttribute("userName",rs.getString("full_name"));s.setAttribute("email",rs.getString("email"));s.setAttribute("role",rs.getString("role"));
                    }
                }go(res,"ADMIN".equals(s.getAttribute("role"))?"admin":"app");return;
            }
            if("logout".equals(action)){s.removeAttribute("userId");s.removeAttribute("role");s.removeAttribute("userName");s.removeAttribute("email");go(res,"app");return;}
            if("saveHours".equals(action)&&admin(s)){String opening=req.getParameter("openingTime"),closing=req.getParameter("closingTime");if(!validPickupTime(opening)||!validPickupTime(closing)||!java.time.LocalTime.parse(opening).isBefore(java.time.LocalTime.parse(closing)))throw new IllegalArgumentException("Set valid opening and closing times between 7:00 AM and 6:00 PM.");try(Connection c=DB.getConnection();PreparedStatement p=c.prepareStatement("UPDATE cafeteria_settings SET opening_time=?,closing_time=? WHERE id=1")){p.setTime(1,Time.valueOf(opening+":00"));p.setTime(2,Time.valueOf(closing+":00"));if(p.executeUpdate()==0)throw new SQLException("Cafeteria settings row is missing; import schema.sql or run the settings migration.");}s.setAttribute("openingTime",opening);s.setAttribute("closingTime",closing);flash(s,"Cafeteria pickup hours updated.");go(res,"admin");return;}
            if("pickupSelection".equals(action)){ String time=req.getParameter("pickupTime"),opening=(String)s.getAttribute("openingTime"),closing=(String)s.getAttribute("closingTime"); if(!validPickupTime(time,opening,closing))throw new IllegalArgumentException("Choose a pickup time within cafeteria hours."); String period=java.time.LocalTime.parse(time).getHour()>=12?"PM":"AM"; s.setAttribute("pickupPeriod",period);s.setAttribute("pickupTime",time);flash(s,"Pickup time saved for your order.");go(res,"app?view=cart");return; }
            if("add".equals(action)||"remove".equals(action)||"quantities".equals(action)){
                Map<Long,Integer> cart=cart(s); long id=Long.parseLong(req.getParameter("itemId"));
                if("add".equals(action))cart.put(id,Math.min(20,cart.getOrDefault(id,0)+1));
                else if("remove".equals(action))cart.remove(id);
                else {int q=Integer.parseInt(req.getParameter("quantity"));if(q<=0)cart.remove(id);else cart.put(id,Math.min(20,q));}
                flash(s,"Cart updated.");go(res,"app?view=cart");return;
            }
            if("checkout".equals(action)){
                if(!signedIn(s)){flash(s,"Sign in before placing an order.");go(res,"app?view=login");return;}
                if(cart(s).isEmpty())throw new IllegalArgumentException("Your cart is empty.");
                String payment=req.getParameter("paymentMode"),rawPhone=req.getParameter("phoneNumber"),rawTime=req.getParameter("pickupTime");
                if(!Set.of("Cash","UPI").contains(payment))throw new IllegalArgumentException("Choose a payment method.");
                String phone=rawPhone==null?"":rawPhone.replaceAll("[\\s()-]","");
                if(!phone.matches("\\+?[0-9]{10,15}"))throw new IllegalArgumentException("Enter a valid phone number with 10 to 15 digits.");
                if(!validPickupTime(rawTime,(String)s.getAttribute("openingTime"),(String)s.getAttribute("closingTime")))throw new IllegalArgumentException("Choose a pickup time within cafeteria hours.");
                java.time.LocalTime pickupTime=java.time.LocalTime.parse(rawTime); String period=pickupTime.getHour()>=12?"PM":"AM";
                try(Connection c=DB.getConnection()){
                    Map<String,String> liveHours=businessHours(c);if(!validPickupTime(rawTime,liveHours.get("openingTime"),liveHours.get("closingTime")))throw new IllegalArgumentException("The pickup time is outside current cafeteria hours. Please choose another time.");c.setAutoCommit(false);BigDecimal total=BigDecimal.ZERO;
                    try(PreparedStatement p=c.prepareStatement("SELECT price FROM food_items WHERE id=? AND available=1")){
                        for(var entry:cart(s).entrySet()){p.setLong(1,entry.getKey());try(ResultSet rs=p.executeQuery()){if(!rs.next())throw new IllegalArgumentException("A menu item is no longer available. Please review your cart.");total=total.add(rs.getBigDecimal(1).multiply(BigDecimal.valueOf(entry.getValue())));}}
                    }
                    long orderId;String pendingToken="P-"+UUID.randomUUID().toString().replace("-","").substring(0,22);
                    try(PreparedStatement p=c.prepareStatement("INSERT INTO orders(user_id,total,payment_mode,pickup_period,pickup_time,phone_number,order_token) VALUES(?,?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){
                        p.setLong(1,(Long)s.getAttribute("userId"));p.setBigDecimal(2,total);p.setString(3,payment);p.setString(4,period);p.setTime(5,Time.valueOf(pickupTime));p.setString(6,phone);p.setString(7,pendingToken);p.executeUpdate();try(ResultSet keys=p.getGeneratedKeys()){if(!keys.next())throw new SQLException("The order ID was not returned.");orderId=keys.getLong(1);}
                    }
                    String orderToken=String.format(Locale.ROOT,"CT-%08d",orderId);
                    try(PreparedStatement p=c.prepareStatement("UPDATE orders SET order_token=? WHERE id=?")){p.setString(1,orderToken);p.setLong(2,orderId);p.executeUpdate();}
                    try(PreparedStatement p=c.prepareStatement("INSERT INTO order_items(order_id,food_id,quantity,unit_price) SELECT ?,id,?,price FROM food_items WHERE id=?")){
                        for(var entry:cart(s).entrySet()){p.setLong(1,orderId);p.setInt(2,entry.getValue());p.setLong(3,entry.getKey());p.addBatch();}p.executeBatch();
                    }
                    c.commit();s.setAttribute("lastOrderId",orderId);s.setAttribute("lastOrderToken",orderToken);cart(s).clear();go(res,"app?view=confirmation");return;
                }
            }            if("saveFood".equals(action)&&admin(s)){
                String name=req.getParameter("name"),desc=req.getParameter("description"),category=req.getParameter("category"),key=req.getParameter("imageKey");
                BigDecimal price=new BigDecimal(req.getParameter("price"));
                if(name.isBlank()||price.signum()<=0||!Set.of("Breakfast","Lunch","Snacks").contains(category)||!Set.of("idli","dosa","upma","meals","paneer","lemon","samosa","chai","meal").contains(key))throw new IllegalArgumentException("Check the item name, category, price and illustration choice.");
                String id=req.getParameter("id");try(Connection c=DB.getConnection()){
                    if(id==null||id.isBlank()){try(PreparedStatement p=c.prepareStatement("INSERT INTO food_items(name,description,category,price,image_key) VALUES(?,?,?,?,?)")){p.setString(1,name);p.setString(2,desc);p.setString(3,category);p.setBigDecimal(4,price);p.setString(5,key);p.executeUpdate();}}
                    else {try(PreparedStatement p=c.prepareStatement("UPDATE food_items SET name=?,description=?,category=?,price=?,image_key=? WHERE id=?")){p.setString(1,name);p.setString(2,desc);p.setString(3,category);p.setBigDecimal(4,price);p.setString(5,key);p.setLong(6,Long.parseLong(id));p.executeUpdate();}}
                }flash(s,"Menu item saved.");go(res,"app?view=admin");return;
            }
            if("availability".equals(action)&&admin(s)){try(Connection c=DB.getConnection();PreparedStatement p=c.prepareStatement("UPDATE food_items SET available=? WHERE id=?")){p.setBoolean(1,Boolean.parseBoolean(req.getParameter("available")));p.setLong(2,Long.parseLong(req.getParameter("itemId")));p.executeUpdate();}flash(s,"Menu availability updated.");go(res,"app?view=admin");return;}
            if("orderStatus".equals(action)&&admin(s)){String status=req.getParameter("status");if(!Set.of("Received","Preparing","Ready","Collected","Cancelled").contains(status))throw new IllegalArgumentException("Choose a valid order status.");try(Connection c=DB.getConnection();PreparedStatement p=c.prepareStatement("UPDATE orders SET status=? WHERE id=?")){p.setString(1,status);p.setLong(2,Long.parseLong(req.getParameter("orderId")));p.executeUpdate();}flash(s,"Order status updated.");go(res,"app?view=admin");return;}
            throw new IllegalArgumentException("Please sign in with an administrator account for that action.");
        }catch(IllegalArgumentException e){flash(s,e.getMessage());}catch(Exception e){getServletContext().log("Cafeteria request failed",e);flash(s,"Could not complete that request. Check the database connection and try again.");}
        String returnTo=switch(Optional.ofNullable(action).orElse("")){case "login"->"app?view=login";case "register"->"app?view=register";case "checkout"->"app?view=checkout";case "saveFood","availability","orderStatus"->"app?view=admin";default->"app";};
        go(res,returnTo);
    }
    private List<Map<String,Object>> fallbackMenu(){
        return List.of(
            menuItem(1,"Idli & sambar","Soft steamed idlis, bright sambar and coconut chutney.","Breakfast",35,"idli"),
            menuItem(2,"Masala dosa","Crisp golden dosa filled with spiced potato.","Breakfast",55,"dosa"),
            menuItem(3,"Vegetable upma","Warm semolina with vegetables, curry leaves and cashews.","Breakfast",40,"upma"),
            menuItem(4,"South Indian veg meals","Rice, seasonal sides, dal, curd and pickle.","Lunch",85,"meals"),
            menuItem(5,"Paneer rice bowl","Paneer tossed with peppers over fragrant rice.","Lunch",75,"paneer"),
            menuItem(6,"Lemon rice","Tangy rice with roasted peanuts and curry leaves.","Lunch",55,"lemon"),
            menuItem(7,"Samosa","Flaky pastry with a gently spiced potato filling.","Snacks",20,"samosa"),
            menuItem(8,"Masala chai & puff","Fresh chai paired with a warm vegetable puff.","Snacks",35,"chai"));
    }
    private Map<String,Object> menuItem(long id,String name,String description,String category,int price,String imageKey){
        Map<String,Object> item=new HashMap<>();item.put("id",id);item.put("name",name);item.put("description",description);item.put("category",category);item.put("price",BigDecimal.valueOf(price));item.put("imageKey",imageKey);item.put("available",true);return item;
    }
    private List<Map<String,Object>> fallbackCartRows(Map<Long,Integer> cart){
        List<Map<String,Object>> rows=new ArrayList<>();for(Map<String,Object> item:fallbackMenu()){long id=(Long)item.get("id");Integer quantity=cart.get(id);if(quantity!=null){Map<String,Object> row=new HashMap<>(item);row.put("quantity",quantity);row.put("lineTotal",((BigDecimal)item.get("price")).multiply(BigDecimal.valueOf(quantity)));rows.add(row);}}return rows;
    }    private List<Map<String,Object>> items(Connection c,boolean all)throws SQLException{
        List<Map<String,Object>> out=new ArrayList<>();try(PreparedStatement p=c.prepareStatement("SELECT id,name,description,category,price,image_key,available FROM food_items "+(all?"":"WHERE available=1 ")+"ORDER BY FIELD(category,'Breakfast','Lunch','Snacks'),id");ResultSet r=p.executeQuery()){
            while(r.next()){Map<String,Object> x=new HashMap<>();x.put("id",r.getLong("id"));x.put("name",r.getString("name"));x.put("description",r.getString("description"));x.put("category",r.getString("category"));x.put("price",r.getBigDecimal("price"));x.put("imageKey",r.getString("image_key"));x.put("available",r.getBoolean("available"));out.add(x);}}
        return out;
    }
    private List<Map<String,Object>> cartRows(Connection c,Map<Long,Integer> cart)throws SQLException{
        List<Map<String,Object>> out=new ArrayList<>();try(PreparedStatement p=c.prepareStatement("SELECT id,name,price,image_key FROM food_items WHERE id=?")){
            for(var e:cart.entrySet()){p.setLong(1,e.getKey());try(ResultSet r=p.executeQuery()){if(r.next()){Map<String,Object>x=new HashMap<>();x.put("id",r.getLong(1));x.put("name",r.getString(2));x.put("price",r.getBigDecimal(3));x.put("imageKey",r.getString(4));x.put("quantity",e.getValue());x.put("lineTotal",r.getBigDecimal(3).multiply(BigDecimal.valueOf(e.getValue())));out.add(x);}}}}
        return out;
    }
    private boolean validPickupTime(String raw){return validPickupTime(raw,"07:00","18:00");}
    private boolean validPickupTime(String raw,String opening,String closing){
        try{java.time.LocalTime t=java.time.LocalTime.parse(raw),open=java.time.LocalTime.parse(opening),close=java.time.LocalTime.parse(closing);return !t.isBefore(java.time.LocalTime.of(7,0))&&!t.isAfter(java.time.LocalTime.of(18,0))&&!t.isBefore(open)&&!t.isAfter(close)&&t.getMinute()%15==0&&t.getSecond()==0;}catch(Exception e){return false;}
    }
    private Map<String,String> businessHours(Connection c)throws SQLException{
        try(PreparedStatement p=c.prepareStatement("SELECT opening_time,closing_time FROM cafeteria_settings WHERE id=1");ResultSet r=p.executeQuery()){if(r.next()){Map<String,String>x=new HashMap<>();x.put("openingTime",r.getTime(1).toString().substring(0,5));x.put("closingTime",r.getTime(2).toString().substring(0,5));return x;}}throw new SQLException("Cafeteria hours have not been configured.");
    }
    private Map<String,Object> adminStats(Connection c)throws SQLException{
        Map<String,Object> out=new HashMap<>();String sql="SELECT COUNT(*) total_orders,COALESCE(SUM(CASE WHEN DATE(created_at)=CURDATE() THEN 1 ELSE 0 END),0) today_orders,COALESCE(SUM(CASE WHEN DATE(created_at)=CURDATE() AND status<>'Cancelled' THEN total ELSE 0 END),0) today_revenue,COALESCE(SUM(CASE WHEN status IN ('Received','Preparing','Ready') THEN 1 ELSE 0 END),0) open_orders,COALESCE(SUM(CASE WHEN status='Collected' THEN 1 ELSE 0 END),0) collected_orders,COALESCE(SUM(CASE WHEN status='Cancelled' THEN 1 ELSE 0 END),0) cancelled_orders,COALESCE(SUM(CASE WHEN status<>'Cancelled' THEN total ELSE 0 END),0) total_revenue FROM orders";
        try(PreparedStatement p=c.prepareStatement(sql);ResultSet r=p.executeQuery()){if(r.next())for(String key:List.of("total_orders","today_orders","today_revenue","open_orders","collected_orders","cancelled_orders","total_revenue"))out.put(key,r.getObject(key));}
        try(PreparedStatement p=c.prepareStatement("SELECT COUNT(*) FROM users WHERE role='STUDENT'");ResultSet r=p.executeQuery()){if(r.next())out.put("student_count",r.getLong(1));}
        try(PreparedStatement p=c.prepareStatement("SELECT COUNT(*) FROM food_items WHERE available=1");ResultSet r=p.executeQuery()){if(r.next())out.put("available_items",r.getLong(1));}
        return out;
    }
    private List<Map<String,Object>> salesDays(Connection c)throws SQLException{
        List<Map<String,Object>> out=new ArrayList<>();String sql="SELECT DATE(created_at) sale_date,COUNT(*) order_count,COALESCE(SUM(CASE WHEN status<>'Cancelled' THEN total ELSE 0 END),0) revenue FROM orders WHERE created_at>=CURRENT_DATE-INTERVAL 6 DAY GROUP BY DATE(created_at) ORDER BY sale_date DESC";
        try(PreparedStatement p=c.prepareStatement(sql);ResultSet r=p.executeQuery()){while(r.next()){Map<String,Object>x=new HashMap<>();x.put("sale_date",r.getDate("sale_date"));x.put("order_count",r.getLong("order_count"));x.put("revenue",r.getBigDecimal("revenue"));out.add(x);}}return out;
    }
    private List<Map<String,Object>> popularItems(Connection c)throws SQLException{
        List<Map<String,Object>> out=new ArrayList<>();String sql="SELECT f.name,COALESCE(SUM(oi.quantity),0) quantity,COALESCE(SUM(oi.quantity*oi.unit_price),0) sales FROM order_items oi JOIN food_items f ON f.id=oi.food_id JOIN orders o ON o.id=oi.order_id WHERE o.status<>'Cancelled' GROUP BY f.id,f.name ORDER BY quantity DESC,sales DESC LIMIT 5";
        try(PreparedStatement p=c.prepareStatement(sql);ResultSet r=p.executeQuery()){while(r.next()){Map<String,Object>x=new HashMap<>();x.put("name",r.getString("name"));x.put("quantity",r.getLong("quantity"));x.put("sales",r.getBigDecimal("sales"));out.add(x);}}return out;
    }    private List<Map<String,Object>> orders(Connection c)throws SQLException{
        List<Map<String,Object>> out=new ArrayList<>();try(PreparedStatement p=c.prepareStatement("SELECT o.id,o.order_token,o.phone_number,o.pickup_time,o.total,o.payment_mode,o.pickup_period,o.status,o.created_at,u.full_name,u.roll_no FROM orders o JOIN users u ON u.id=o.user_id ORDER BY o.created_at DESC");ResultSet r=p.executeQuery()){
            while(r.next()){Map<String,Object>x=new HashMap<>();for(String k:List.of("id","order_token","phone_number","pickup_time","total","payment_mode","pickup_period","status","created_at"))x.put(k,r.getObject(k));x.put("student",r.getString("full_name"));x.put("rollNo",r.getString("roll_no"));out.add(x);}}
        return out;
    }
}
