package tw.ccsh.campusmap;

import android.app.*;
import android.os.Bundle;
import android.graphics.*;
import android.content.Context;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
  private JSONObject project;
  private final ArrayList<JSONObject> anchors=new ArrayList<>();
  private final Map<Integer,JSONObject> byId=new HashMap<>();
  private final Map<Integer,JSONObject> floors=new HashMap<>();
  private final ArrayList<Integer> route=new ArrayList<>(), pages=new ArrayList<>(), pageStarts=new ArrayList<>();
  private Spinner start, end;
  private TextView status, pageText;
  private Button prev,next;
  private MapView map;
  private int page=0;
  private int id(JSONObject o){return o.optInt("id");}
  private int floor(int id){return byId.get(id).optInt("floor");}
  private int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+0.5f);}
  @Override public void onCreate(Bundle state){super.onCreate(state);
    try {
      ByteArrayOutputStream b=new ByteArrayOutputStream(); InputStream in=getAssets().open("map.json"); byte[] buf=new byte[4096]; int n; while((n=in.read(buf))!=-1)b.write(buf,0,n);in.close();
      project=new JSONObject(b.toString("UTF-8")); JSONArray a=project.getJSONArray("anchors"),f=project.getJSONArray("floors");
      for(int i=0;i<f.length();i++){JSONObject x=f.getJSONObject(i);floors.put(id(x),x);}
      for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);anchors.add(x);byId.put(id(x),x);}
      build();
    } catch(Exception e){TextView t=new TextView(this);t.setText("無法開啟地圖資料："+e.getMessage());setContentView(t);}
  }
  private void build(){
    LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(12),dp(8),dp(12),dp(8));
    TextView title=new TextView(this);title.setText("家齊高中地圖路徑導覽");title.setTextSize(22);title.setTextColor(Color.rgb(20,72,120));root.addView(title);
    ArrayList<String> names=new ArrayList<>();for(JSONObject a:anchors){JSONObject f=floors.get(a.optInt("floor"));names.add(a.optInt("id")+"  "+a.optString("name")+"（"+(f==null?"?":f.optString("name"))+"）");}
    ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,names);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    TextView l1=new TextView(this);l1.setText("起始點");root.addView(l1);start=new Spinner(this);start.setAdapter(adapter);root.addView(start);
    TextView l2=new TextView(this);l2.setText("結束點");root.addView(l2);end=new Spinner(this);end.setAdapter(adapter);if(anchors.size()>1)end.setSelection(1);root.addView(end);
    Button search=new Button(this);search.setText("確定：計算最短路徑");search.setOnClickListener(v->findRoute());root.addView(search);
    status=new TextView(this);status.setText("請選擇起點與終點");status.setTextSize(15);root.addView(status);
    map=new MapView(this);root.addView(map,new LinearLayout.LayoutParams(-1,0,1));
    LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER_VERTICAL);prev=new Button(this);prev.setText("上一頁");next=new Button(this);next.setText("下一頁");pageText=new TextView(this);pageText.setGravity(Gravity.CENTER);nav.addView(prev,new LinearLayout.LayoutParams(0,-2,1));nav.addView(pageText,new LinearLayout.LayoutParams(0,-2,2));nav.addView(next,new LinearLayout.LayoutParams(0,-2,1));root.addView(nav);
    prev.setOnClickListener(v->{if(page>0){page--;refresh();}});next.setOnClickListener(v->{if(page+1<pages.size()){page++;refresh();}});setContentView(root);refresh();
  }
  private static class Edge{int to;double distance;Edge(int t,double d){to=t;distance=d;}}
  private static class Node implements Comparable<Node>{int id;double d;Node(int i,double d){id=i;this.d=d;}public int compareTo(Node n){return Double.compare(d,n.d);}}
  private void findRoute(){
    if(anchors.isEmpty())return; int source=id(anchors.get(start.getSelectedItemPosition())),target=id(anchors.get(end.getSelectedItemPosition()));
    Map<Integer,List<Edge>> graph=new HashMap<>();for(JSONObject a:anchors)graph.put(id(a),new ArrayList<>());
    JSONArray edges=project.optJSONArray("edges");if(edges!=null)for(int i=0;i<edges.length();i++){JSONObject e=edges.optJSONObject(i);if(e==null)continue;int a=e.optInt("a"),b=e.optInt("b");double d=e.optDouble("distance",-1),r=e.optDouble("reverse",d);if(graph.containsKey(a)&&graph.containsKey(b)){if(d>0&&!Double.isNaN(d)&&!Double.isInfinite(d))graph.get(a).add(new Edge(b,d));if(r>0&&!Double.isNaN(r)&&!Double.isInfinite(r))graph.get(b).add(new Edge(a,r));}}
    Map<Integer,Double> dist=new HashMap<>();Map<Integer,Integer> prior=new HashMap<>();PriorityQueue<Node> q=new PriorityQueue<>();dist.put(source,0.0);q.add(new Node(source,0));
    while(!q.isEmpty()){Node cur=q.poll();if(cur.d>dist.get(cur.id))continue;if(cur.id==target)break;for(Edge e:graph.get(cur.id)){double candidate=cur.d+e.distance;if(candidate<(dist.containsKey(e.to)?dist.get(e.to):Double.POSITIVE_INFINITY)){dist.put(e.to,candidate);prior.put(e.to,cur.id);q.add(new Node(e.to,candidate));}}}
    route.clear();pages.clear();pageStarts.clear();page=0;
    if(!dist.containsKey(target)){status.setText("這兩個錨點目前沒有連通路徑。");refresh();return;}
    for(int at=target;;at=prior.get(at)){route.add(at);if(at==source)break;}Collections.reverse(route);
    for(int i=0;i<route.size();i++){int f=floor(route.get(i));if(pages.isEmpty()||pages.get(pages.size()-1)!=f){pages.add(f);pageStarts.add(i);}}
    status.setText(String.format(java.util.Locale.TAIWAN,"最短距離：%.2f 公尺",dist.get(target)));refresh();
  }
  private void refresh(){if(pages.isEmpty()){pageText.setText("尚未選擇路徑");prev.setEnabled(false);next.setEnabled(false);map.floorId=-1;}else{int id=pages.get(page);pageText.setText(floors.get(id).optString("name")+"  "+(page+1)+" / "+pages.size());prev.setEnabled(page>0);next.setEnabled(page+1<pages.size());map.floorId=id;}map.invalidate();}
  private class MapView extends View {
    int floorId=-1,cache=-1;Bitmap bitmap;Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    MapView(Context c){super(c);setBackgroundColor(Color.WHITE);}
    protected void onDraw(Canvas canvas){super.onDraw(canvas);if(floorId<0)return;
      if(cache!=floorId){try(InputStream in=getAssets().open("floor_"+floorId+".png")){bitmap=BitmapFactory.decodeStream(in);cache=floorId;}catch(IOException e){bitmap=null;}}
      if(bitmap==null)return;float scale=Math.min((float)getWidth()/bitmap.getWidth(),(float)getHeight()/bitmap.getHeight());float ox=(getWidth()-bitmap.getWidth()*scale)/2,oy=(getHeight()-bitmap.getHeight()*scale)/2;
      canvas.drawBitmap(bitmap,null,new RectF(ox,oy,ox+bitmap.getWidth()*scale,oy+bitmap.getHeight()*scale),paint);
      paint.setColor(Color.rgb(225,45,42));paint.setStrokeWidth(dp(3));paint.setStyle(Paint.Style.STROKE);
      int first=pageStarts.get(page), last=page+1<pageStarts.size()?pageStarts.get(page+1):route.size();
      for(int i=first;i+1<last;i++){JSONObject a=byId.get(route.get(i)),b=byId.get(route.get(i+1));if(a.optInt("floor")!=floorId||b.optInt("floor")!=floorId)continue;float x1=ox+(float)a.optDouble("x")*scale,y1=oy+(float)a.optDouble("y")*scale,x2=ox+(float)b.optDouble("x")*scale,y2=oy+(float)b.optDouble("y")*scale;canvas.drawLine(x1,y1,x2,y2,paint);float angle=(float)Math.atan2(y2-y1,x2-x1),len=dp(10);canvas.drawLine(x2,y2,x2-len*(float)Math.cos(angle-.55),y2-len*(float)Math.sin(angle-.55),paint);canvas.drawLine(x2,y2,x2-len*(float)Math.cos(angle+.55),y2-len*(float)Math.sin(angle+.55),paint);}
      paint.setStyle(Paint.Style.FILL);for(int i=first;i<last;i++){JSONObject a=byId.get(route.get(i));if(a.optInt("floor")!=floorId)continue;float x=ox+(float)a.optDouble("x")*scale,y=oy+(float)a.optDouble("y")*scale;paint.setColor(i==0?Color.rgb(0,140,75):i==route.size()-1?Color.rgb(225,45,42):Color.rgb(25,100,190));canvas.drawCircle(x,y,dp(5),paint);}paint.setColor(Color.BLACK);
    }
  }
}
