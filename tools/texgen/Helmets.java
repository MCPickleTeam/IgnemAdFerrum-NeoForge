import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Locale;
import javax.imageio.ImageIO;

public class Helmets {
 interface P { int at(int i, int j, int w, int h); }
 record F(double[][] v, double[][] uv, int[] tex, int tw, int th, double[] n, String tag) {}
 static final String[] KINDS = {"sallet", "kettle_hat", "shishak", "barbute", "great_helm", "bascinet"};
 static final String[] METALS = {"steel", "iron", "bronze", "rusty_iron", "black_steel", "hartstal", "moralite", "cursed_moralite"};
 static final int[][] RAMPS = {
  {0xff20242b, 0xff343b45, 0xff4d5763, 0xff6b7782, 0xff8d9aa4, 0xffb2bec5, 0xffdbe4e8},
  {0xff1f1e1f, 0xff343334, 0xff4b4a4b, 0xff656463, 0xff81807d, 0xff9f9d98, 0xffc4c1ba},
  {0xff3b2a1b, 0xff573a21, 0xff74491f, 0xff935c2c, 0xffb0713a, 0xffcb8b4c, 0xffe8b276},
  {0xff2a2422, 0xff3f3632, 0xff564a44, 0xff6f6159, 0xff8a7b70, 0xffa5978a, 0xffc4b8a8},
  {0xff07080b, 0xff111317, 0xff1c1d21, 0xff29282c, 0xff39363a, 0xff534d51, 0xff7f7777},
  {0xff171b21, 0xff272e37, 0xff3b4551, 0xff566371, 0xff758393, 0xff97a5b3, 0xffc0ccd7},
  {0xff100b0a, 0xff1e1513, 0xff2e1f1c, 0xff402a26, 0xff533632, 0xff674540, 0xff7e5d56},
  {0xff0b0d0a, 0xff161a13, 0xff242a1f, 0xff343c2c, 0xff47513b, 0xff5a6449, 0xff747d5b}};
 static int[] mailOf(String metal) { return metal.equals("bronze") ? new int[] {0xff3b2a1b, 0xff57402a, 0xff74532f, 0xffa87a45} : metal.equals("black_steel") ? new int[] {0xff0a0b0e, 0xff17181c, 0xff26252a, 0xff423b40}
  : metal.equals("moralite") ? new int[] {0xff130e0d, 0xff231816, 0xff372421, 0xff533833} : metal.equals("cursed_moralite") ? new int[] {0xff0f110d, 0xff1b2017, 0xff2c3325, 0xff4b553b} : new int[] {0xff23272c, 0xff3a4047, 0xff565e66, 0xff7a848c}; }
 static final int[] RUST = {0xff43291b, 0xff5c3c28, 0xff765038, 0xff8d664a};
 static final int[] BRS = {0xff3d2c10, 0xff5f4519, 0xff866326, 0xffa98335, 0xffc9a24a, 0xffe0c071, 0xfff3e0a8};
 static final int[] LE = {0xff2a1a10, 0xff432a19, 0xff5f3d25, 0xff7b5233};
 static final int[] WOOL = {0xffa89c80, 0xffc4b898, 0xffd8ccb0};
 static int[] links = {0xff23272c, 0xff3a4047, 0xff565e66, 0xff7a848c};
 static List<F> fs = new ArrayList<>();
 static String tag = "";
 static final int[] FURS = {0xff3b2c1f, 0xff594431, 0xff7a6047, 0xff9c8062, 0xffbda283};
 static int[] plumage = {0xff8a8478, 0xffb3ada0, 0xffd2cdc1, 0xffe9e5da};
 static final String[] PLUME = {"....33333...","..333232333.",".33232322323",".32322222232","33222..22322","322......232","32........22","32........2.","21.........."};
 static void pairOf(double x0,double x1,double y0,double y1,double z0,double z1,int w,int h,int d,P p,P e){for(int g=-1;g<2;g+=2){double a=g<0?-x1:x0,b=g<0?-x0:x1;
  q(v(a,y0,z1),v(b,y0,z1),v(b,y1,z1),v(a,y1,z1),w,h,e);q(v(b,y0,z0),v(a,y0,z0),v(a,y1,z0),v(b,y1,z0),w,h,e);q(v(b,y0,z1),v(b,y0,z0),v(b,y1,z0),v(b,y1,z1),d,h,p);q(v(a,y0,z0),v(a,y0,z1),v(a,y1,z1),v(a,y1,z0),d,h,p);q(v(a,y1,z1),v(b,y1,z1),v(b,y1,z0),v(a,y1,z0),w,d,e);q(v(a,y0,z0),v(b,y0,z0),v(b,y0,z1),v(a,y0,z1),w,d,e);}}
 static P furry(){return(i,j,w,h)->FURS[cl((j==0?4:j==h-1?2:3)-(hash(i,j,8)%4==0?1:0)+(hash(i,j,9)%7==0?1:0),0,4)];}
 static void furRing(double y0,double y1,double x,boolean top){P f=furry();hex(y0,x,-x,x,y1,x,-x,x,11,2,11,f,f,f,top?f:null,f);}
 static void furFlaps(double y){P f=furry();pairOf(4.02,5.15,.4,y,-2.2,1.8,1,4,4,f,f);}
 static void plume(double y){two(v(0,y,1.6),v(0,y,-9.4),v(0,y+7.6,-9.4),v(0,y+7.6,1.6),12,9,(i,j,w,h)->PLUME[j].charAt(i)=='.'?0:plumage[PLUME[j].charAt(i)-'0']);}
 static void nasal(int[] m){hex(2.1,.65,4,4.8,4.9,.65,4,4.95,1,3,1,(i,j,w,h)->m[j==0?5:j==h-1?4:6],all(m[3]),null,null,all(m[1]));}
 static void cheeks(int[] m){pairOf(4.02,4.8,.5,5.1,-.4,3.5,1,5,4,(i,j,w,h)->j==h-1?m[2]:i==0||i==w-1?m[5]:tone(m,3.6+(hash(i,j,63)%3-1)*.35),all(m[4]));}
 static P slits(int[] m,boolean up){return(i,j,w,h)->{int r=up?h-1-j:j;return r==0?m[6]:r==1?(i==0||i==w-1||i==5?m[4]:0xff0a0b0d):r==3?(i==2||i==4||i==6||i==8?0xff14171c:tone(m,3)):i==0||i==w-1?m[2]:tone(m,(i==5?5:3.8)+(hash(i,j,61)%3-1)*.35);};}
 static void borrowedVisor(int[] m,double y0,double z0,double y1,double z1,boolean arms){P in=all(m[1]);
  only("visor,!up",()->hex(.8,4.8,1.3,5,4.9,5.1,1.3,5.5,11,4,4,slits(m,false),(i,j,w,h)->j==0?m[5]:j==1&&i==0?0xff0a0b0d:i==w-1&&j==1?BRS[5]:tone(m,3+(hash(i,j,62)%3-1)*.35),all(m[2]),all(m[4]),in));
  only("visor,up",()->{hex(y0,5.1,z0,z0+.95,y1,4.8,z1,z1+1.4,11,4,1,slits(m,true),all(m[4]),all(m[2]),all(m[6]),in);if(arms)pairOf(4.7,5.15,5.9,7.1,0,z0+.35,1,1,6,(i,j,w,h)->i==0||i==w-1?BRS[5]:m[4],all(m[3]));});}
 static void salletVisor(int[] m){P in=all(m[1]);
  only("visor,!up",()->hex(.8,4.8,1.3,5,4.9,5.1,1.3,5.5,11,4,4,slits(m,false),(i,j,w,h)->j==0?m[5]:j==1&&i==0?0xff0a0b0d:i==w-1&&j==1?BRS[5]:tone(m,3+(hash(i,j,62)%3-1)*.35),all(m[2]),all(m[4]),in));
  only("visor,up",()->{hex(5.9,5.1,5.25,6.2,9.9,4.8,5.5,6.9,11,4,1,slits(m,true),all(m[4]),all(m[2]),all(m[6]),in);pairOf(4.7,5.15,5.9,7.1,0,5.6,1,1,6,(i,j,w,h)->i==0||i==w-1?BRS[5]:m[4],all(m[3]));});}
 static void snout(int[] n,P under){double z=3,t=7.9,lo=-.7,tip=1.9;P dk=steel(n,3.5,109,0,0,0,0);
   q(v(-.8,3.2,t),v(.8,3.2,t),v(5.05,5.8,z),v(-5.05,5.8,z),10,5,(i,j,a,b)->j==1&&i!=4&&i!=5&&i>0&&i<9?0xff0a0b0d:j==0||j==2?n[6]:tone(n,i==4||i==5?5.4:4.4));
   q(v(-5.05,lo,z),v(5.05,lo,z),v(.8,tip,t),v(-.8,tip,t),10,5,under);two(v(.8,tip,t),v(5.05,lo,z),v(5.05,5.8,z),v(.8,3.2,t),6,6,(i,j,a,b)->i>0&&i<5&&j>1&&j<4&&(i+j)%2==0?0xff14171c:dk.at(i,j,a,b));
   q(v(-.8,tip,t),v(.8,tip,t),v(.8,3.2,t),v(-.8,3.2,t),1,1,all(n[6]));q(v(5.05,lo,z),v(-5.05,lo,z),v(-5.05,5.8,z),v(5.05,5.8,z),10,6,all(n[2]));}
 static void tilt(int from,double deg,double py,double pz){double r=Math.toRadians(deg),co=Math.cos(r),si=Math.sin(r);for(int k=from;k<fs.size();k++){F f=fs.get(k);double[][] o=new double[4][];for(int i=0;i<4;i++){double y=f.v[i][1]-py,z=f.v[i][2]-pz;o[i]=v(f.v[i][0],py+y*co+z*si,pz+z*co-y*si);}fs.set(k,new F(o,f.uv,f.tex,f.tw,f.th,v(f.n[0],f.n[1]*co+f.n[2]*si,f.n[2]*co-f.n[1]*si),f.tag));}}
 static void only(String name, Runnable draw) { tag = name; draw.run(); tag = ""; }

 static double[] sub(double[] a,double[] b){return new double[]{a[0]-b[0],a[1]-b[1],a[2]-b[2]};}
 static double dot(double[] a,double[] b){return a[0]*b[0]+a[1]*b[1]+a[2]*b[2];}
 static double[] cr(double[] a,double[] b){return new double[]{a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]};}
 static double[] nm(double[] a){double l=Math.sqrt(dot(a,a));return new double[]{a[0]/l,a[1]/l,a[2]/l};}
 static double[] v(double x,double y,double z){return new double[]{x,y,z};}
 static double[] m(double[] a){return v(-a[0],a[1],a[2]);}
 static void two(double[] a,double[] b,double[] c,double[] d,int w,int h,P p){if(p==null)return;q(a,b,c,d,w,h,p);q(m(b),m(a),m(d),m(c),w,h,(i,j,x,y)->p.at(x-1-i,j,x,y));}
 static int cl(int a,int lo,int hi){return Math.max(lo,Math.min(hi,a));}
 static int hash(int a,int b,int c){int h=a*374761393+b*668265263+c*69069;h=(h^(h>>>13))*1274126177;return(h^(h>>>16))&0x7fffffff;}
 static int shade(int c,double f){return 0xff000000|cl((int)(((c>>16)&255)*f),0,255)<<16|cl((int)(((c>>8)&255)*f),0,255)<<8|cl((int)((c&255)*f),0,255);}
 static void hex(double y0,double x0,double k0,double f0,double y1,double x1,double k1,double f1,int w,int h,int d,P fr,P si,P ba,P to,P bo){
  q(v(-x0,y0,f0),v(x0,y0,f0),v(x1,y1,f1),v(-x1,y1,f1),w,h,fr);q(v(x0,y0,k0),v(-x0,y0,k0),v(-x1,y1,k1),v(x1,y1,k1),w,h,ba);
  two(v(x0,y0,f0),v(x0,y0,k0),v(x1,y1,k1),v(x1,y1,f1),d,h,si);q(v(-x1,y1,f1),v(x1,y1,f1),v(x1,y1,k1),v(-x1,y1,k1),w,d,to);q(v(-x0,y0,k0),v(x0,y0,k0),v(x0,y0,f0),v(-x0,y0,f0),w,d,bo);}
 static P all(int c){return(i,j,w,h)->c;}
 static int tone(int[] m,double t){t=Math.max(0,Math.min(6,Math.round(t*3)/3.));int a=(int)t,b=Math.min(6,a+1);double f=t-a;int c=0xff;for(int k=16;k>=0;k-=8)c=c<<8|(int)(((m[a]>>k)&255)*(1-f)+((m[b]>>k)&255)*f);return c;}
 static P steel(int[] m,double base,int seed,double top,double bot,double side,double mid){return(i,j,w,h)->{double u=(i+.5)/w,x=(j+.5)/h,c=Math.abs(i-(w-1)/2.);
   double t=base+1.15*Math.exp(-Math.pow((u+x*.18-.34)/.13,2))+.55*Math.exp(-Math.pow((u+x*.18-.8)/.09,2));
   if(j==0)t+=top;if(j==h-1)t+=bot;if(i==0||i==w-1)t+=side;else if(i==1||i==w-2)t+=side*.35;if(c<1.6)t+=mid*(c<.6?1:.7);
   t+=(hash(i,j,seed)%100/100.-.5)*.75;
   int di=2+hash(seed,1,5)%Math.max(1,w-4),dj=hash(seed,2,5)%h;if(j==dj&&(i==di||i==di+1))t-=.85;if(j==dj+1&&i==di+1)t+=.6;
   int si=w-3-hash(seed,3,5)%3,sj=hash(seed,4,5)%2;if(i==si-(j-sj)&&j>=sj&&j<sj+3)t+=.75;return tone(m,t);};}
 static P dots(P p,int[] m,int row,int step,int off){return(i,j,w,h)->j==row&&i%step==off?m[6]:j==row+1&&i%step==off?m[1]:p.at(i,j,w,h);}
 static void q(double[] a,double[] b,double[] c,double[] d,int w,int h,P p){if(p==null)return;
  double[] base=dot(sub(b,a),sub(b,a))>1e-6?sub(b,a):sub(c,d);double[] U=nm(base),N=nm(cr(sub(c,a),sub(d,b)));double[] V=nm(cr(N,U));
  double[][] vs={a,b,c,d},uv=new double[4][];double u0=1e9,u1=-1e9,v0=1e9,v1=-1e9;
  for(var x:vs){double s=dot(x,U),t=dot(x,V);u0=Math.min(u0,s);u1=Math.max(u1,s);v0=Math.min(v0,t);v1=Math.max(v1,t);}
  for(int i=0;i<4;i++)uv[i]=new double[]{(dot(vs[i],U)-u0)/(u1-u0)*w,(v1-dot(vs[i],V))/(v1-v0)*h};
  int[] t=new int[w*h];for(int j=0;j<h;j++)for(int i=0;i<w;i++)t[j*w+i]=p.at(i,j,w,h);
  fs.add(new F(vs,uv,t,w,h,N,tag));}
 static void straps(){P s=(i,j,w,h)->i==0?LE[1]:LE[2];two(v(4.2,-.1,.9),v(4.2,-.1,-.6),v(4.2,6,-1.2),v(4.2,6,.3),2,6,s);q(v(-4.2,-.15,.9),v(4.2,-.15,.9),v(4.2,-.15,-.6),v(-4.2,-.15,-.6),8,2,s);}
 static void mail(double top,double x,double zf,double zb,int h){P c=(i,j,w,hh)->j==hh-1&&i%2==0?0:links[j==0?1:((i+j)%2==0?3:1)];double y=.05;
  q(v(6,y,zb-.9),v(-6,y,zb-.9),v(-x,top,zb),v(x,top,zb),12,h,c);two(v(6,y,zf+.5),v(6,y,zb-.9),v(x,top,zb),v(x,top,zf),8,h,c);}
 static void wool(double y0,double y1,double back){P p=(i,j,w,h)->WOOL[j==h-1?0:hash(i,j,31)%3==0?1:2];double e=4.45;q(v(-e,y0,e),v(e,y0,e),v(e,y1,e),v(-e,y1,e),9,1,p);two(v(e,y0,e),v(e,y0,back),v(e,y1,back),v(e,y1,e),back>0?3:9,1,p);if(back<0)q(v(e,y0,-e),v(-e,y0,-e),v(-e,y1,-e),v(e,y1,-e),9,1,p);}
 static void collar(){P c=(i,j,w,h)->j==h-1&&i%2==0?0:links[j==0?1:((i+j)%2==0?3:1)];double t=.6,y=-1.3,a=4.8,b=5.7;q(v(-b,y,b),v(b,y,b),v(a,t,a),v(-a,t,a),12,3,c);q(v(b,y,-b),v(-b,y,-b),v(-a,t,-a),v(a,t,-a),12,3,c);two(v(b,y,b),v(b,y,-b),v(a,t,-a),v(a,t,a),12,3,c);}
 static void kind(int k, int[] m) {
  switch(k){
  case 0->{skull(m);salletVisor(m);only("nasal",()->nasal(m));only("cheeks",()->cheeks(m));only("plume",()->plume(9.2));only("fur",()->furRing(6,7.5,5.35,true));only("chained",()->mail(3.2,4.8,1.3,-4.8,4));only("lined",()->wool(4.2,5,1.4));}
  case 1->{int[] n=m;only("fur",()->{furRing(3.5,4.6,4.9,false);furFlaps(4);});only("plume",()->plume(9.1));only("nasal",()->nasal(n));only("cheeks",()->cheeks(n));borrowedVisor(n,6.7,5,10.3,5.1,false);only("strap",Helmets::straps);P w=dots(steel(m,3.6,71,.8,-1,-.7,0),m,2,3,1),t=steel(m,4.2,72,.6,.6,.6,0);
   hex(5.6,4.7,-4.7,4.7,9.1,4.1,-4.1,4.1,10,4,10,w,w,w,t,null);
   P e=(i,j,a,b)->i%5==2?n[6]:n[4];hex(4.5,7.4,-7.4,7.4,5.2,7.4,-7.4,7.4,14,1,14,e,e,e,null,all(m[1]));
   P sl=steel(m,3.8,73,-1.6,.7,0,0);hex(5.2,7.4,-7.4,7.4,6.5,4.5,-4.5,4.5,14,3,14,sl,sl,sl,null,null);
   only("chained",()->mail(4.6,4.8,1.3,-4.8,5));only("lined",()->wool(3.9,4.6,-4.45));}
  case 2->{int[] n=m;only("cheeks",()->cheeks(n));only("fur",()->{furRing(4.7,6.7,5.5,true);furFlaps(5);});only("plume",()->plume(12.1));borrowedVisor(n,6.75,5,10.3,4.7,false);P bn=(i,j,a,b)->i%3==1?BRS[6]:BRS[3+(i+j)%2];only("edge,!fur",()->hex(4.9,4.85,-4.85,4.85,6.5,4.85,-4.85,4.85,10,2,10,bn,bn,bn,all(BRS[4]),all(n[1])));P pl=(i,j,a,b)->j==0?n[5]:tone(n,3.2+(hash(i,j,77)%3-1)*.35);only("!edge,!fur",()->hex(4.9,4.85,-4.85,4.85,6.5,4.85,-4.85,4.85,10,2,10,pl,pl,pl,all(n[4]),all(n[1])));
   P fl=(i,j,a,b)->tone(n,(i%2==0?4.6:2.7)+(j==0?.8:0)-(j==b-1?.9:0)+(hash(i,j,75)%3-1)*.3);P wl=steel(m,3.5,76,.3,-.9,-.5,0);hex(6.5,4.6,-4.6,4.6,8.2,4.6,-4.6,4.6,10,2,10,wl,wl,wl,null,null);hex(8.2,4.6,-4.6,4.6,12.2,.8,-.8,.8,10,5,10,fl,fl,fl,null,null);
   only("edge,!plume",()->hex(12.2,.8,-.8,.8,14.6,.3,-.3,.3,1,3,1,(i,j,a,b)->BRS[5-j],(i,j,a,b)->BRS[4-j],(i,j,a,b)->BRS[4-j],all(BRS[6]),null));only("!edge,!plume",()->hex(12.2,.8,-.8,.8,13,.4,-.4,.4,1,1,1,all(n[4]),all(n[3]),all(n[3]),all(n[5]),null));
   only("nasal",()->hex(2,.6,4.1,4.85,4.9,.6,4.1,4.85,1,3,1,(i,j,a,b)->n[j==b-1?4:5],all(n[3]),null,null,all(n[1])));only("chained",()->mail(5,4.85,1.6,-4.85,5));only("lined",()->wool(4.2,4.9,-4.45));}
  case 3->{int[] n=m;only("plume",()->plume(9.9));only("fur",()->furRing(5.4,7,5.25,true));only("nasal",()->nasal(n));borrowedVisor(n,5.9,5.25,9.9,5.5,true);P f=steel(m,3.9,81,.4,-.7,-.6,0);
   hex(.15,4.75,-4.75,4.75,8.2,4.75,-4.75,4.75,10,8,10,(i,j,a,b)->j==4&&i>0&&i<9||j>4&&(i==4||i==5)?0:j==3||j==5&&i>0&&i<9||j>5&&(i==3||i==6)?n[j==3?6:5]:f.at(i,j,a,b),dots(steel(m,3.3,82,.5,-.9,-.6,0),m,6,4,1),steel(m,3.3,83,.5,-.9,-.6,-.5),null,all(m[1]));
   hex(8.2,4.75,-4.75,4.75,10.3,.45,-3.6,3.6,10,3,10,steel(m,4.7,84,0,0,-.3,0),steel(m,4,85,.9,0,-.3,0),steel(m,3.7,86,0,0,-.3,0),all(m[6]),null);only("chained",Helmets::collar);}
  case 4->{int[] n=m;only("plume",()->plume(9));only("fur",()->furRing(5,6.5,5.35,true));P f=steel(m,3.7,91,.5,-.8,-.6,0);
   hex(.15,5,-5,5,5,5,-5,5,10,5,10,(i,j,a,b)->j==1&&i>0&&i<9?0xff0a0b0d:(j==3&&i>5&&i<9&&i%2==0||j==4&&i>5&&i<9&&i%2==1)?0xff14171c:f.at(i,j,a,b),dots(steel(m,3.2,92,.6,-.9,-.6,0),m,3,3,1),steel(m,3,93,.6,-.9,-.6,0),all(m[4]),all(m[1]));
   P u=dots(steel(m,4,94,.7,-1.1,-.6,0),m,2,3,0);hex(5,4.7,-4.7,4.7,9.3,4.4,-4.4,4.4,10,4,10,u,u,u,steel(m,4.4,95,.6,.6,.6,0),null);only("chained",Helmets::collar);
  }
  default->{int[] n=m;only("plume",()->plume(10));only("fur",()->furRing(5.2,6.8,5.2,true));hex(4.9,4.75,-4.75,4.75,8.2,4.75,-4.75,4.75,10,3,10,steel(m,3.9,101,.5,-.6,-.6,0),steel(m,3.4,102,.5,-.2,-.6,0),steel(m,3.3,103,.5,-.2,-.6,0),null,null);
   hex(1.2,4.75,-4.75,3.3,4.9,4.75,-4.75,3.3,10,4,9,all(m[2]),dots(steel(m,3.2,104,0,-.9,-.6,0),m,2,3,1),steel(m,3.1,105,0,-.9,-.6,0),null,all(m[1]));
   q(v(-4.75,4.9,3.3),v(4.75,4.9,3.3),v(4.75,4.9,4.75),v(-4.75,4.9,4.75),10,1,all(m[1]));
   hex(8.2,4.75,-4.75,4.75,11,1,-3.4,-1,10,4,10,steel(m,4.8,106,.5,0,-.3,0),steel(m,4,107,.5,0,-.3,0),steel(m,3.5,108,.5,0,-.3,0),all(m[6]),null);
   only("nasal",()->nasal(n));P jaw=(i,j,a,b)->j==b-1||i==0||i==a-1?n[5]:(i==2||i==4||i==6||i==7)&&(j==1||j==2)&&(i+j)%2==0?0xff14171c:tone(n,3.6+(hash(i,j,111)%3-1)*.35);only("visor,!up",()->snout(n,jaw));int k0=fs.size();only("visor,up",()->snout(n,jaw));tilt(k0,62,5.3,-.3);only("chained",()->mail(2.2,4.8,1.6,-4.8,3));only("lined",()->wool(4.2,4.9,-4.45));}}}
 static void skull(int[] m){only("strap",Helmets::straps);
  hex(5.2,4.7,-4.7,4.7,8.9,4.7,-4.7,4.7,11,4,11,steel(m,3.7,41,1.1,-1.1,-.7,-.5),steel(m,3.3,42,1,-.3,-.7,0),null,steel(m,4.5,46,.6,.6,.6,-1.2),null);q(v(-4.7,5.2,1.4),v(4.7,5.2,1.4),v(4.7,5.2,4.7),v(-4.7,5.2,4.7),11,3,all(m[1]));
  P ch=steel(m,2.9,47,0,-.8,-.4,0);hex(2.4,4.7,-4.7,1.4,5.2,4.7,-4.7,1.4,10,3,6,all(m[3]),(a,b,w,h)->b==1&&(a==1||a==4)?m[5]:b==2&&(a==1||a==4)?m[1]:ch.at(a,b,w,h),null,null,all(m[1]));
  q(v(4.7,2.4,-4.7),v(-4.7,2.4,-4.7),v(-4.7,8.9,-4.7),v(4.7,8.9,-4.7),11,7,steel(m,3.4,48,1.1,-1.2,-.7,-.5));
  P bf=steel(m,4,49,0,0,-.5,0);hex(4.9,5.25,2.4,5.25,5.9,5.25,2.4,5.25,12,1,3,(a,b,w,h)->a==1||a==4||a==7||a==10?m[6]:a==2||a==5||a==8||a==11?shade(bf.at(a,b,w,h),.78):bf.at(a,b,w,h),(a,b,w,h)->a==1?m[6]:m[4],all(m[2]),steel(m,5,51,0,0,0,0),all(m[1]));
  double g=.5,o=5.2;P cs=(a,b,w,h)->tone(m,4+(hash(a,b,6)%3-1)*.35+(a==0||a==w-1?.7:0));
  hex(8.9,g,-o,o,9.8,g,-o,o,1,1,11,(a,b,w,h)->m[6],cs,(a,b,w,h)->m[5],(a,b,w,h)->tone(m,6-(hash(b,3,6)%3)*.35),null);
  P st=(a,b,w,h)->tone(m,5.3-b*.1+(hash(b,7,6)%3-1)*.3),sd=(a,b,w,h)->tone(m,4.2-b*.1);
  hex(5.9,g,4.7,o,8.9,g,4.7,o,1,3,1,st,sd,null,null,null);hex(3.3,g,-o,-4.7,8.9,g,-o,-4.7,1,6,1,null,sd,st,null,all(m[1]));
  double[] a=v(5.3,1,-7.2),c=v(4.9,2.2,-4),a2=v(5.3,1.9,-7.2),c2=v(4.9,3.4,-4);
  q(a,m(a),m(a2),a2,11,1,steel(m,4.9,52,0,0,-.5,0));q(a2,m(a2),m(c2),c2,11,3,steel(m,4,53,-1.3,.7,-.3,0));two(c,a,a2,c2,3,1,steel(m,3.3,54,0,0,0,0));q(m(a),a,c,m(c),11,3,all(m[1]));q(m(c),c,c2,m(c2),11,1,all(m[2]));}

 static String num(double x) { String s = String.format(Locale.ROOT, "%.3f", x + 0.0); s = s.replaceAll("0+$", "").replaceAll("\\.$", ""); return s.equals("-0") ? "0" : s; }

 static int[][] pack(int width) {
  Integer[] order = new Integer[fs.size()];
  for (int i = 0; i < order.length; i++) order[i] = i;
  Arrays.sort(order, (a, b) -> fs.get(b).th != fs.get(a).th ? fs.get(b).th - fs.get(a).th : fs.get(b).tw - fs.get(a).tw);
  int[][] at = new int[order.length][];
  int x = 0, y = 0, row = 0;
  for (int i : order) {
   F f = fs.get(i);
   if (x + f.tw + 2 > width) { x = 0; y += row; row = 0; }
   at[i] = new int[] {x + 1, y + 1};
   x += f.tw + 2;
   row = Math.max(row, f.th + 2);
  }
  int height = 16;
  while (height < y + row) height *= 2;
  int[][] all = Arrays.copyOf(at, at.length + 1);
  all[at.length] = new int[] {width, height};
  return all;
 }

 static BufferedImage paint(int[][] at, boolean rusty) {
  int[] size = at[at.length - 1];
  var img = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_ARGB);
  for (int n = 0; n < fs.size(); n++) {
   F f = fs.get(n);
   for (int j = -1; j <= f.th; j++) for (int i = -1; i <= f.tw; i++) {
    int c = f.tex[cl(j, 0, f.th - 1) * f.tw + cl(i, 0, f.tw - 1)];
    if (rusty && (c >>> 24) > 0 && !Set.of("strap", "lined", "fur", "plume").contains(f.tag)) c = rust(c, cl(i, 0, f.tw - 1), cl(j, 0, f.th - 1), n);
    img.setRGB(at[n][0] + i, at[n][1] + j, c);
   }
  }
  return img;
 }

 static int rust(int c, int i, int j, int seed) {
  double l = (((c >> 16) & 255) * .3 + ((c >> 8) & 255) * .59 + (c & 255) * .11) / 255;
  int spot = hash(i / 2, j / 2, seed + 7) % 10 + (hash(i, j, seed) % 5 - 2);
  return l < .12 || spot > 2 ? c : RUST[cl((int) (l * 5.2), 0, 3)];
 }

 static BufferedImage stain(BufferedImage skin, int[] tones, int share, int seed) {
  var img = new BufferedImage(skin.getWidth(), skin.getHeight(), BufferedImage.TYPE_INT_ARGB);
  for (int y = 0; y < skin.getHeight(); y++) for (int x = 0; x < skin.getWidth(); x++) {
   int spot = hash(x / 3, y / 2, seed) % 10 + hash(x, y, seed) % 3;
   if (skin.getRGB(x, y) >>> 24 > 127 && spot < share) img.setRGB(x, y, tones[hash(x, y, seed + 1) % tones.length]);
  }
  return img;
 }

 static String place = "head", span = "";
 static java.util.function.Function<F, String> extra = f -> "";
 static final Set<String> BARE = Set.of("fur", "plume", "visor", "nasal", "cheeks", "chained", "strap");
 static boolean plain(F f) {
  for (String one : f.tag.replace("~", "").split(",")) if (BARE.contains(one)) return true;
  int soft = 0, seen = 0;
  for (int c : f.tex) if (c >>> 24 != 0) { seen++; if (((c >> 16) & 255) > (c & 255) + 12) soft++; }
  return seen == 0 || soft * 2 > seen && Math.min(f.tw, f.th) <= 2;
 }
 static void mesh(Path file, int[][] at) throws Exception {
  int[] size = at[at.length - 1];
  List<String> quads = new ArrayList<>();
  for (int n = 0; n < fs.size(); n++) {
   F f = fs.get(n);
   var s = new StringBuilder("    { ");
   String tag = f.tag.replace("~", "");
   if (!tag.isEmpty() && !tag.equals("strap")) s.append("\"when\": \"").append(tag).append("\", ");
   if (f.tag.endsWith("~")) s.append("\"own\": true, ");
   if (plain(f)) s.append("\"plain\": true, ");
   s.append(extra.apply(f));
   s.append("\"at\": [");
   for (int i = 0; i < 4; i++) s.append(i == 0 ? "" : ", ").append(num(f.v[i][0])).append(", ").append(num(-f.v[i][1])).append(", ").append(num(-f.v[i][2]));
   s.append("], \"uv\": [");
   for (int i = 0; i < 4; i++) s.append(i == 0 ? "" : ", ").append(num(at[n][0] + f.uv[i][0])).append(", ").append(num(at[n][1] + f.uv[i][1]));
   quads.add(s.append("], \"normal\": [").append(num(f.n[0])).append(", ").append(num(-f.n[1])).append(", ").append(num(-f.n[2])).append("] }").toString());
  }
  Files.createDirectories(file.getParent());
  Files.writeString(file, "{\n  \"texture_size\": [" + size[0] + ", " + size[1] + "],\n  \"trim\": \"" + place + "\"" + span + ",\n  \"quads\": [\n" + String.join(",\n", quads) + "\n  ]\n}\n");
 }

 static final String[][] ICONS = {
  {"................", "................", "......00000.....", "....006555400...", "...06555544330..", "..065555443330..", "..055554443330..", "..026254443330..", ".06665655433330.", ".00000015443320.", "......s.05443320", "......s.01544332", "......s..0000000", "......sss.......", "................", "................"},
  {"................", "................", "................", ".....000000.....", "....06655440....", "....05554430....", "...0655544330...", "...0262526230...", ".00055544433000.", "0665555444433310", "0266226226226220", ".00000000000000.", "...s........s...", "...s........s...", "....ss....ss....", "......ssss......"},
  {"................", "................", "......0550......", ".....063520.....", "....06352510....", "...0635253520...", "..063525352510..", "..055445443310..", "..066555555430..", "..000000000000..", "................", "................", "................", "................", "................", "................"},
  {"................", "......0000......", "....00665400....", "...0665554430...", "..066555444330..", "..055555444330..", "..066666555540..", "..05kkkkkkkk30..", "..05kkkkkkkk30..", "..05544kk44330..", "..05544kk44330..", "..04544kk44320..", "..02632kk32620..", "...000ssss000...", "................", "................"},
  {"................", "....00000000....", "...0665554430...", "...0555444330...", "...0625262520...", "..000000000000..", "..066665555440..", "..05kkk55kkk30..", "..055545544330..", "..055545544330..", "..0554454k4k30..", "..055445k4k430..", "..0444454k4k20..", "..026442244260..", "...000ssss000...", "................"},
  {"................", "........00......", "......006500....", ".....06655430...", "....0655544330..", "...06555443330..", "...05554443330..", "..066kkk443330..", ".0665554443330..", "06655k54433330..", "0155k5k4433330..", ".01445k4333330..", "...00043333320..", "......0000000...", "................", "................"}};
 static final String[][] BOWLS = {
  {"................", "................", "......00000.....", "....006555400...", "...06555544330..", "..065555443330..", "..055554443330..", "..026254443330..", ".06665655433330.", ".00000015443320.", "........05443320", "........01544332", ".........0000000", "................", "................", "................"},
  {"................", "................", "................", ".....000000.....", "....06655440....", "....05554430....", "...0655544330...", "...0262526230...", ".00055544433000.", "0665555444433310", "0266226226226220", ".00000000000000.", "................", "................", "................", "................"},
  {"................", "................", "......0550......", ".....063520.....", "....06352510....", "...0635253520...", "..063525352510..", "..055445443310..", "..044433333220..", "..000000000000..", "................", "................", "................", "................", "................", "................"},
  {"................", "......0000......", "....00665400....", "...0665554430...", "..066555444330..", "..055555444330..", "..066666555540..", "..05kkkkkkkk30..", "..05kkkkkkkk30..", "..05544kk44330..", "..05544kk44330..", "..04544kk44320..", "..04433kk33220..", "...0000000000...", "................", "................"},
  {"................", "....00000000....", "...0665554430...", "...0555444330...", "...0554444330...", "..000000000000..", "..066665555440..", "..05kkk55kkk30..", "..055545544330..", "..055545544330..", "..0554454k4k30..", "..055445k4k430..", "..0444454k4k20..", "..044443333220..", "...0000000000...", "................"},
  {"................", "........00......", "......006500....", ".....06655430...", "....0655544330..", "...06555443330..", "...05554443330..", "......04433330..", "......04433330..", "......04433330..", "......04433330..", "......04433330..", "......03333320..", ".......000000...", "................", "................"}};
 static final String[][] MAIL = {
  {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", ".......mnmnmnmn.", ".......nmnmnmnm.", ".......m.m.m.m..", "................"},
  {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "..mnm......mnm..", "..nmn......nmn..", "..m.m......m.m..", "................"},
  {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "..mnm......mnm..", "..nmn......nmn..", "..mnm......mnm..", "..nmn......nmn..", "..m.m......m.m..", "................"},
  {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "..mnmnmnmnmnmn..", "..nmnmnmnmnmnm..", "..m.m.m.m.m.m..."},
  {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "..mnmnmnmnmnmn..", "..n.n.n.n.n.n..."},
  {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", ".....mnmnmnmnm..", ".....nmnmnmnmn..", ".....m.m.m.m.m.."}};
 static final String[][] LINING = {
  {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "..wWwwW.........", "................", "................", "................", "................", "................"},
  {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "....wWwwWwwW....", "................", "................", "................"},
  {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "....wWw..wWw....", "................", "................", "................", "................", "................"},
  {"................", "................", "................", "................", "................", "................", "................", "....wWwwWwwW....", "................", "................", "................", "................", "................", "................", "................", "................"},
  {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "....wWwwWwwW....", "................"},
  {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "......wWwwWww...", "................", "................"}};

 static final Map<String, String[]> PARTS = Map.ofEntries(
  Map.entry("sallet_visor", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", ".0666650........", ".0kkkk50........", ".0554540B.......", ".044440.........", ".00000..........", "................", "................"}),
  Map.entry("sallet_visor_up", new String[] {"................", "................", "................", "................", ".00000..........", ".066660.........", ".0kkk50.........", ".05455B.........", ".00000..........", "................", "................", "................", "................", "................", "................", "................"}),
  Map.entry("sallet_nasal", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "..65............", "..54............", "..32............", "................", "................", "................"}),
  Map.entry("sallet_cheeks", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", ".....655........", ".....544........", ".....43.........", ".....00.........", "................", "................"}),
  Map.entry("shishak_nasal", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", ".......54.......", ".......54.......", ".......32.......", "................", "................", "................"}),
  Map.entry("shishak_edge", new String[] {".......YB.......", ".......Ba.......", "................", "................", "................", "................", "................", "................", "..BYBBYBBYBBYB..", "..aBaBaBaBaBaB..", "................", "................", "................", "................", "................", "................"}),
  Map.entry("shishak_cheeks", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "..064......640..", "..054......530..", "..032......320..", "...00......00...", "................", "................"}),
  Map.entry("kettle_hat_fur", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "...fFfFfFfFfF...", "...Ff......fF...", "...f........f...", "................"}),
  Map.entry("shishak_fur", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "..FfFfFFfFfFFf..", "..fFfFfFFfFfFf..", "..Ff........Ff..", "..f..........f..", "................", "................", "................", "................"}),
  Map.entry("bascinet_visor_up", new String[] {"................", "................", "....00..........", "...0650.........", "..066k50........", ".066k5500.......", "..0554400.......", "...00000........", "................", "................", "................", "................", "................", "................", "................", "................"}),
  Map.entry("bascinet_nasal", new String[] {"................", "................", "................", "................", "................", "................", "................", "....65..........", "....54..........", "....43..........", "................", "................", "................", "................", "................", "................"}),
  Map.entry("kettle_hat_visor", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "...0666666660...", "...0kkk55kkk0...", "...0545454540...", "....00000000....", "................"}),
  Map.entry("kettle_hat_visor_up", new String[] {"................", "................", "................", "................", "................", "...0000000000...", "...0545454540...", "...0kkk55kkk0...", "...0666666660...", "................", "................", "................", "................", "................", "................", "................"}),
  Map.entry("kettle_hat_nasal", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", ".......65.......", ".......54.......", ".......32.......", "................", "................"}),
  Map.entry("kettle_hat_cheeks", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "...64......64...", "...53......53...", "...32......32...", "...00......00...", "................"}),
  Map.entry("shishak_visor", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "..066666666660..", "..0kkkk55kkkk0..", "..055454545440..", "...0000000000...", "................", "................"}),
  Map.entry("shishak_visor_up", new String[] {"................", "................", "................", "................", "...0000000000...", "...0545454540...", "...0kkk55kkk0...", "...0666666660...", "................", "................", "................", "................", "................", "................", "................", "................"}),
  Map.entry("barbute_visor", new String[] {"................", "................", "................", "................", "................", "................", "................", ".06666666666660.", ".0kkkkk55kkkkk0.", ".05554555545550.", ".0545k4545k4540.", "..000000000000..", "................", "................", "................", "................"}),
  Map.entry("barbute_visor_up", new String[] {"................", "................", "..000000000000..", ".05554555545550.", ".0kkkkk55kkkkk0.", ".06666666666660.", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................"}),
  Map.entry("barbute_nasal", new String[] {"................", "................", "................", "................", "................", "................", "................", ".......65.......", ".......54.......", ".......54.......", ".......32.......", "................", "................", "................", "................", "................"}),
  Map.entry("sallet_fur", new String[] {"................", "................", "................", "................", "................", "................", "..FfFFfFfFFfFf..", "..fFfFfFfFfFfF..", "................", "................", "................", "................", "................", "................", "................", "................"}),
  Map.entry("barbute_fur", new String[] {"................", "................", "................", "................", "..FfFFfFfFFfFf..", "..fFfFfFfFfFfF..", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................"}),
  Map.entry("great_helm_fur", new String[] {"................", "................", "................", "................", "..FfFFfFfFFfFf..", "..fFfFfFfFfFfF..", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................"}),
  Map.entry("bascinet_fur", new String[] {"................", "................", "................", "................", "................", "...FfFfFFfFfFf..", "...fFfFfFfFfFF..", "................", "................", "................", "................", "................", "................", "................", "................", "................"}),
  Map.entry("helmet_plume", new String[] {"......PPPPP.....", ".....QPPPPPPP...", "..........QPPPP.", "............QPP.", ".............QPP", ".............QP.", "..............Q.", "................", "................", "................", "................", "................", "................", "................", "................", "................"}));

 static void part(Path items, Path models, String id, BufferedImage image) throws Exception { save(image, items.resolve(id + ".png")); flat(models, id, id); }
 static BufferedImage difference(BufferedImage whole, BufferedImage bare) {
  var img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
  for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (whole.getRGB(x, y) != bare.getRGB(x, y)) img.setRGB(x, y, whole.getRGB(x, y));
  return img;
 }
 static BufferedImage paintOnly(int[][] at, boolean rusty, boolean plume) {
  var all = new ArrayList<>(fs);
  for (int i = 0; i < fs.size(); i++) { F f = fs.get(i); if (f.tag.equals("plume") != plume) fs.set(i, new F(f.v, f.uv, new int[f.tex.length], f.tw, f.th, f.n, f.tag)); }
  BufferedImage skin = paint(at, rusty);
  fs.clear(); fs.addAll(all);
  return skin;
 }

 static BufferedImage icon(String[] rows, int[] ramp, boolean rusty, int seed) {
  var img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
  for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
   char c = rows[y].charAt(x);
   if (c == '.') continue;
   int p = switch (c) {
    case 's' -> LE[x % 2 == 0 ? 2 : 1];
    case 'a' -> BRS[2];
    case 'B' -> BRS[4];
    case 'Y' -> BRS[6];
    case 'k' -> 0xff0e1013;
    case 'm' -> links[1];
    case 'n' -> links[3];
    case 'f' -> FURS[1 + hash(x, y, 3) % 2];
    case 'F' -> FURS[3];
    case 'P' -> hash(x, y, 4) % 3 == 0 ? 0xffd2cdc1 : 0xffe9e5da;
    case 'Q' -> 0xffa8a294;
    case 'w' -> WOOL[2];
    case 'W' -> WOOL[0];
    default -> ramp[c - '0'];
   };
   img.setRGB(x, y, rusty && Character.isDigit(c) && c > '0' ? rust(p, x, y, seed) : p);
  }
  return img;
 }

 static BufferedImage grey(BufferedImage icon) {
  var img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
  double top = 1;
  for (int pass = 0; pass < 2; pass++) for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
   int c = icon.getRGB(x, y);
   double l = ((c >> 16) & 255) * .3 + ((c >> 8) & 255) * .59 + (c & 255) * .11;
   if (c >>> 24 == 0) continue;
   if (pass == 0) top = Math.max(top, l); else { int g = cl((int) (l * 255 / top), 0, 255); img.setRGB(x, y, 0xff000000 | g << 16 | g << 8 | g); }
  }
  return img;
 }

 static BufferedImage layered(BufferedImage image) {
  for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
   int c = image.getRGB(x, y), r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
   if (c >>> 24 == 0 || b < r || b - r > 34 || g < r || r + g + b < 110) continue;
   double band = Math.sin(1.57 * y + 1.6 * Math.sin(x * .55)), by = band > .4 ? 1.15 : band < -.4 ? .8 : 1;
   image.setRGB(x, y, c & 0xff000000 | (int) Math.min(255, r * by) << 16 | (int) Math.min(255, g * by) << 8 | (int) Math.min(255, b * by));
  }
  return image;
 }
 static BufferedImage rotten(BufferedImage image) {
  for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
   int c = image.getRGB(x, y), r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
   if (c >>> 24 == 0 || g <= r || r < b || Math.sin(x * .9 + 1.3 * Math.sin(y * .7)) + Math.sin(y * 1.1 + 1.7 * Math.sin(x * .5)) < 1.3) continue;
   image.setRGB(x, y, c & 0xff000000 | (int) (g * .98) << 16 | (int) (g * .66) << 8 | (int) (g * .58));
  }
  return image;
 }
 static void save(BufferedImage image, Path file) throws Exception {
  String name = file.getFileName().toString();
  if (name.startsWith("hartstal_") && !name.matches(".*_(dirt|blood|dye|trim)\\.png")) layered(image);
  if (name.startsWith("cursed_moralite_") && !name.matches(".*_(dirt|blood|dye|trim)\\.png")) rotten(image);
  Files.createDirectories(file.getParent()); ImageIO.write(image, "png", file.toFile()); }
 static String model(String id) { return "{ \"type\": \"minecraft:model\", \"model\": \"epos:item/" + id + "\" }"; }
 static BufferedImage trimmed(BufferedImage icon, int top, int bottom) {
  var img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
  for (int y = top; y <= bottom; y++) for (int x = 0; x < 16; x++) {
   int near = 9;
   for (int b = -2; b <= 2; b++) for (int a = -2; a <= 2; a++) {
    int u = x + a, w = y + b;
    if (u < 0 || w < 0 || u > 15 || w > 15 || icon.getRGB(u, w) >>> 24 == 0) near = Math.min(near, Math.abs(a) + Math.abs(b));
   }
   if (near == 2) { int g = (x + y) % 3 == 0 ? 255 : x + y < 15 ? 232 : 190; img.setRGB(x, y, 0xff000000 | g * 0x10101); }
  }
  return img;
 }
 static String trim(String kind) {
  return "{ \"type\": \"minecraft:condition\", \"property\": \"minecraft:has_component\", \"component\": \"minecraft:trim\", \"on_true\": { \"type\": \"minecraft:model\", \"model\": \"epos:item/" + kind + "_ornament\", \"tints\": [ { \"type\": \"epos:trim\" } ] }, \"on_false\": { \"type\": \"minecraft:empty\" } }";
 }
 static String when(String component, String value, String id) { return whenModel(component, value, model(id)); }
 static boolean drawn(String part, int k) { return PARTS.containsKey(KINDS[k] + "_" + part); }
 static String fitted(String look, String name) { return fittedModel(look, metal -> model(metal + "_" + name)); }
 static String fittedModel(String look, java.util.function.UnaryOperator<String> shown) {
  List<String> cases = new ArrayList<>();
  for (String metal : METALS) cases.add("{ \"when\": \"" + metal + "\", \"model\": " + shown.apply(metal) + " }");
  return "{ \"type\": \"minecraft:select\", \"property\": \"epos:fitted\", \"look\": \"" + look + "\", \"cases\": [ " + String.join(", ", cases) + " ], \"fallback\": { \"type\": \"minecraft:empty\" } }";
 }
 static String whenModel(String component, String value, String shown) { return "{ \"type\": \"minecraft:select\", \"property\": \"minecraft:component\", \"component\": \"epos:" + component + "\", \"cases\": [ { \"when\": " + value + ", \"model\": " + shown + " } ], \"fallback\": { \"type\": \"minecraft:empty\" } }"; }
 static void flat(Path models, String id, String texture) throws Exception { Files.createDirectories(models); Files.writeString(models.resolve(id + ".json"), "{ \"parent\": \"minecraft:item/generated\", \"textures\": { \"layer0\": \"epos:item/" + texture + "\" } }\n"); }

 public static void main(String[] args) throws Exception {
  Path assets = Path.of("src/main/resources/assets/epos"), worn = assets.resolve("textures/entity/worn"), items = assets.resolve("textures/item"), models = assets.resolve("models/item");
  for (int k = 0; k < KINDS.length; k++) for (int m = 0; m < METALS.length; m++) {
   fs.clear();
   links = mailOf(METALS[m]);
   kind(k, RAMPS[m]);
   boolean rusty = METALS[m].equals("rusty_iron");
   String id = METALS[m] + "_" + KINDS[k];
   int[][] at = pack(64);
   BufferedImage skin = paint(at, rusty);
   save(skin, worn.resolve(id + ".png"));
   save(stain(skin, new int[] {0xff4a3826, 0xff5a4630, 0xff3b2c1d}, 6, 51), worn.resolve(id + "_dirt.png"));
   save(stain(skin, new int[] {0xff5e1210, 0xff74181a, 0xff470c0c}, 4, 77), worn.resolve(id + "_blood.png"));
   BufferedImage whole = icon(ICONS[k], RAMPS[m], rusty, k), empty = icon(BOWLS[k], RAMPS[m], rusty, k);
   boolean bascinet = KINDS[k].equals("bascinet"), sallet = KINDS[k].equals("sallet"), shishak = KINDS[k].equals("shishak"), plumed = true;
   save(bascinet ? empty : whole, items.resolve(id + ".png"));
   if (bascinet) part(items, models, id + "_visor", difference(whole, empty));
   for (String add : new String[] {"visor", "visor_up", "nasal", "cheeks"}) if (PARTS.containsKey(KINDS[k] + "_" + add)) part(items, models, id + "_" + add, icon(PARTS.get(KINDS[k] + "_" + add), RAMPS[m], rusty, k));
   if (plumed) {
    save(paintOnly(at, rusty, false), worn.resolve(id + "_trim.png"));
    int[] kept = plumage;
    plumage = new int[] {0xff8a8a8a, 0xffb4b4b4, 0xffd8d8d8, 0xffffffff};
    fs.clear();
    kind(k, RAMPS[m]);
    save(paintOnly(at, rusty, true), worn.resolve(id + "_dye.png"));
    plumage = kept;
   }
   save(icon(MAIL[k], RAMPS[m], false, k), items.resolve(id + "_chained.png"));
   if (m == 0) part(items, models, KINDS[k] + "_lined", icon(LINING[k], RAMPS[m], false, k));
   if (m == 0 && PARTS.containsKey(KINDS[k] + "_fur")) part(items, models, KINDS[k] + "_fur", icon(PARTS.get(KINDS[k] + "_fur"), RAMPS[m], false, k));
   BufferedImage bare = icon(BOWLS[k], RAMPS[m], rusty, k);
   save(bare, items.resolve(id + "_bowl.png"));
   flat(models, id + "_chained", id + "_chained");
   List<String> all = new ArrayList<>();
   all.add(when("chained", "true", id + "_chained"));
   if (plumed) all.add(whenModel("plume", "true", "{ \"type\": \"minecraft:model\", \"model\": \"epos:item/helmet_plume\", \"tints\": [ { \"type\": \"minecraft:dye\", \"default\": -1 } ] }"));
   all.add(model(id));
   if (m == 0) part(items, models, KINDS[k] + "_ornament", trimmed(bascinet ? empty : whole, 0, 11));
   all.add(trim(KINDS[k]));
   all.add(when("lining", "\"wool\"", KINDS[k] + "_lined"));
   if (drawn("edge", k)) {
    if (m == 0) part(items, models, KINDS[k] + "_edge", icon(PARTS.get(KINDS[k] + "_edge"), RAMPS[m], false, k));
    all.add(when("edging", "\"brass\"", KINDS[k] + "_edge"));
   }
   if (drawn("cheeks", k)) all.add(fitted("cheeks", KINDS[k] + "_cheeks"));
   if (drawn("nasal", k)) all.add(fitted("nasal", KINDS[k] + "_nasal"));
   if (drawn("visor_up", k)) {
    String kind = KINDS[k];
    all.add(fittedModel("visor", metal -> "{ \"type\": \"minecraft:select\", \"property\": \"minecraft:component\", \"component\": \"epos:visor_up\", \"cases\": [ { \"when\": true, \"model\": " + model(metal + "_" + kind + "_visor_up") + " } ], \"fallback\": " + model(metal + "_" + kind + "_visor") + " }"));
   }
   if (drawn("fur", k)) all.add(when("fur", "true", KINDS[k] + "_fur"));
   Files.writeString(assets.resolve("items/" + id + ".json"), "{ \"model\": { \"type\": \"minecraft:composite\", \"models\": [ " + String.join(", ", all) + " ] } }\n");
   span = KINDS[k].equals("kettle_hat") ? ",\n  \"trim_span\": [-9.8, -3.4]" : "";
   if (m == 0) mesh(assets.resolve("worn_mesh/" + KINDS[k] + ".json"), at);
   if (METALS[m].equals("iron")) for (String part : new String[] {"", "_bowl"}) {
    save(grey(part.isEmpty() && !bascinet ? icon(ICONS[k], RAMPS[m], false, k) : bare), items.resolve("metal_base/" + KINDS[k] + part + ".png"));
    flat(models.resolve("metal_base"), KINDS[k] + part, "metal_base/" + KINDS[k] + part);
   }
  }
  part(items, models, "helmet_plume", icon(PARTS.get("helmet_plume"), RAMPS[0], false, 0));
  System.out.println("helmets: " + KINDS.length * METALS.length);
 }
}
