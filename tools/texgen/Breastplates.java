import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class Breastplates extends Helmets {
 static final String[] CHESTS = {"cuirass", "peascod_cuirass", "banded_cuirass", "brigandine", "coat_of_plates", "lamellar", "scale_armor", "bekhterets", "mirror_armor", "cuir_bouilli_cuirass"};
 static int[] MT = RAMPS[0], BRS = new int[7];
 static final int[] LT={0xff24160d,0xff3a2416,0xff553520,0xff6f482c,0xff8a5d3b,0xffa5754d,0xffc19467};
 static final int[] GN={0xff1f150e,0xff322217,0xff463122,0xff5a402c,0xff6d4f37,0xff805f44,0xff967254};
 static final int[] RD={0xff4a4132,0xff7a6c54,0xffb0a184,0xffc1b395};
 static final int[] FU={0xff3b2c1f,0xff594431,0xff7a6047,0xff9c8062,0xffbda283};
 static final int[] CL={0xff5c5343,0xff8a7d66,0xffaa9c80,0xffc2b597,0xffd0c4a8,0xffdcd2b9,0xffe8e0cb};
 static int[] ML = {0xff23272c,0xff3a4047,0xff565e66,0xff7a848c};
 static final double X=4.5,TOP=.42,YF=-10.3,YB=-8.7,K=-2.5;
 static final int[][] DYED = {LT, null, null, CL, GN, RD, LT, null, LT, LT};
 static void bx(double x0,double x1,double y0,double y1,double z0,double z1,int w,int h,int d,P p,P top,P bot){
  q(v(x0,y0,z1),v(x1,y0,z1),v(x1,y1,z1),v(x0,y1,z1),w,h,p);q(v(x1,y0,z0),v(x0,y0,z0),v(x0,y1,z0),v(x1,y1,z0),w,h,p);q(v(x1,y0,z1),v(x1,y0,z0),v(x1,y1,z0),v(x1,y1,z1),d,h,p);q(v(x0,y0,z0),v(x0,y0,z1),v(x0,y1,z1),v(x0,y1,z0),d,h,p);q(v(x0,y1,z1),v(x1,y1,z1),v(x1,y1,z0),v(x0,y1,z0),w,d,top);q(v(x0,y0,z0),v(x1,y0,z0),v(x1,y0,z1),v(x0,y0,z1),w,d,bot);}
 static P neck(P p,int[] e){return(i,j,w,h)->{int c=Math.abs(i-w/2);return j==0&&c<3?0:j==1&&c<3||j==0&&c==3?e[5]:p.at(i,j,w,h);};}
 static double[][] z(double... a){double[][] r=new double[a.length/2][];for(int i=0;i<r.length;i++)r[i]=new double[]{a[2*i],a[2*i+1]};return r;}
 static P LB(){return(i,j,w,h)->tone(LT,3.6+(hash(i,j,77)%3-1)*.5+(i==0?.7:0));}
 static void belts(double x,double yb){P l=LB();for(int g=-1;g<2;g+=2){double a=g*x-.5,b=a+1;q(v(a,-3,2.42),v(b,-3,2.42),v(b,.36,2.42),v(a,.36,2.42),1,3,l);q(v(b,-3,-2.42),v(a,-3,-2.42),v(a,.36,-2.42),v(b,.36,-2.42),1,3,l);q(v(a,.36,2.42),v(b,.36,2.42),v(b,.36,-2.42),v(a,.36,-2.42),1,5,l);}
  P c=(i,j,w,h)->i==w/2&&w>6?BRS[5]:tone(LT,j==0?4.6:3);hex(yb-1.3,4.4,-2.46,2.46,yb,4.4,-2.46,2.46,9,1,5,c,c,c,null,null);}
 static void slab(int g,double x,double y0,double y1,double z0,double z1,int w,int h,P f,P e){if(g>0)hex(y0,x,z0,z1,y1,x,z0,z1,w,h,1,f,e,null,e,all(BRS[1]));else hex(y0,x,-z1,-z0,y1,x,-z1,-z0,w,h,1,null,e,f,e,all(BRS[1]));}
 static P shine(int[] m,int sd){return(i,j,w,h)->{double d=(i+j*.8)-(w+h*.8)*.38;double t=3.9+2.2*Math.exp(-d*d/1.1)+.9*Math.exp(-(d-3)*(d-3)/.7)-(j==h-1?.9:0)+(hash(i,j,sd)%3-1)*.2;return tone(m,t);};}
 static P frame(P in){return(i,j,w,h)->i==0||j==0||i==w-1||j==h-1?((i==0||i==w-1)&&(j==0||j==h-1)?BRS[6]:BRS[j==0?5:j==h-1?2:4]):i==1||j==1?shade(in.at(i,j,w,h),.72):in.at(i,j,w,h);}
 static P low(P p,int[] m){return(i,j,w,h)->j==h-1?m[6]:j==h-2?shade(p.at(i,j,w,h),.7):p.at(i,j,w,h);}
 static void back(P p,int[] m){q(v(X,YB,K),v(-X,YB,K),v(-X,TOP,K),v(X,TOP,K),9,9,neck(low(p,m),m));}
 static void flank(double[][] fr,P p){for(int s=1;s<fr.length;s++){double y1=fr[s-1][0],z1=fr[s-1][1],y0=fr[s][0],z0=fr[s][1];if(y0>=YB){two(v(X,y0,z0),v(X,y0,K),v(X,y1,K),v(X,y1,z1),5,(int)Math.max(1,Math.round(y1-y0)),p);continue;}double zm=z1+(z0-z1)*(y1-YB)/(y1-y0);int h1=y1-YB<.05?0:(int)Math.max(1,Math.round(y1-YB));if(h1>0)two(v(X,YB,zm),v(X,YB,K),v(X,y1,K),v(X,y1,z1),5,h1,(i,j,w,h)->p.at(i,j,w,h+2));two(v(X,y0,z0),v(X,y0,z0),v(X,YB,K),v(X,YB,zm),5,2,(i,j,w,h)->p.at(i,j+h1,w,h+h1));}}
 static void lid(double z0,int[] m){q(v(-X,TOP,2.5),v(X,TOP,2.5),v(X,TOP,K),v(-X,TOP,K),9,5,all(m[5]));q(v(-X,YB,K),v(X,YB,K),v(X,YF,z0),v(-X,YF,z0),9,5,all(m[0]));}
 static void shell(double top,double yf,double yb,double zt,double zb,P f,P b,P sd,P tp,int bot){int hf=(int)Math.round(top-yf),hb=(int)Math.round(top-yb);double x=4.45,k=-2.5;
  q(v(-x,yf,zb),v(x,yf,zb),v(x,top,zt),v(-x,top,zt),9,hf,f);if(b!=null)q(v(x,yb,k),v(-x,yb,k),v(-x,top,k),v(x,top,k),9,hb,b);
  if(sd!=null){double zm=zt+(zb-zt)*(top-yb)/(top-yf);two(v(x,yb,zm),v(x,yb,k),v(x,top,k),v(x,top,zt),5,hb,sd);if(yf<yb-.05)two(v(x,yf,zb),v(x,yf,zb),v(x,yb,k),v(x,yb,zm),5,Math.max(1,hf-hb),sd);}
  if(tp!=null)q(v(-x,top,zt),v(x,top,zt),v(x,top,k),v(-x,top,k),9,5,tp);if(b!=null)q(v(-x,yb,k),v(x,yb,k),v(x,yf,zb),v(-x,yf,zb),9,5,all(bot));}
 static P hem(P p,int c){return(i,j,w,h)->j==h-1?c:p.at(i,j,w,h);}
 static void shoulder(double y,double x){P l=LB();for(int g=-1;g<2;g+=2){double a=g*x-.7,b=a+1.4;q(v(a,y,2.55),v(b,y,2.55),v(b,.4,2.45),v(a,.4,2.45),2,2,l);q(v(b,y,-2.55),v(a,y,-2.55),v(a,.4,-2.45),v(b,.4,-2.45),2,2,l);q(v(a,.4,2.45),v(b,.4,2.45),v(b,.4,-2.45),v(a,.4,-2.45),2,5,l);}}
 static final int[] BRASS={0xff3d2c10,0xff5f4519,0xff866326,0xffa98335,0xffc9a24a,0xffe0c071,0xfff3e0a8};
 static final double ZS=.3;
 static void front(){int[] m=MT;belts(2.7,-4.4);P sd=low(steel(m,3.4,773,.4,0,-.4,0),m);q(v(-4.45,-6.3,2.9),v(4.45,-6.3,2.9),v(4.45,.42,2.5),v(-4.45,.42,2.5),9,7,low(neck(steel(m,4,771,.6,0,-.8,0),m),m));
  two(v(4.45,-6.3,2.9),v(4.45,-6.3,ZS),v(4.45,.42,ZS),v(4.45,.42,2.5),3,7,sd);q(v(-4.45,.42,2.5),v(4.45,.42,2.5),v(4.45,.42,ZS),v(-4.45,.42,ZS),9,2,(i,j,w,h)->Math.abs(i-4)<3?0:m[5]);q(v(-4.45,-6.3,ZS),v(4.45,-6.3,ZS),v(4.45,-6.3,2.9),v(-4.45,-6.3,2.9),9,3,all(m[0]));}
 static void belly(double t,double zt,double zb,P f,P sd){int[] m=MT;int h=(int)Math.round(t-YF);q(v(-X,YF,zb),v(X,YF,zb),v(X,t,zt),v(-X,t,zt),9,h,f);two(v(X,YF,zb),v(X,YF,ZS),v(X,t,ZS),v(X,t,zt),3,h,sd);q(v(-X,t,zt),v(X,t,zt),v(X,t,2.5),v(-X,t,2.5),9,1,all(m[6]));q(v(-X,YF,ZS),v(X,YF,ZS),v(X,YF,zb),v(-X,YF,zb),9,3,all(m[0]));}
 static void bands(){int[] m=MT;P b=(i,j,w,h)->j%2==0?(i==1||i==w-2?BRS[6]:tone(m,5-Math.abs(i-(w-1)/2.)*.25)):tone(m,2);belly(-6.2,3.05,2.75,b,(i,j,w,h)->tone(m,j%2==0?4.3:2));}
 static void half(boolean bk){int[] m=MT;shell(.42,-6.3,-6.3,2.5,2.9,low(neck(steel(m,4,771,.6,0,-.8,0),m),m),bk?low(neck(steel(m,3.7,772,.6,0,-.8,0),m),m):null,low(steel(m,3.4,773,.4,0,-.4,0),m),bk?all(m[5]):null,m[0]);}
 static void whole(){int from=fs.size();half(true);F f=fs.get(from);fs.set(from,new F(f.v(),f.uv(),f.tex(),f.tw(),f.th(),f.n(),"back~"));}
 static void under2(double z1,double z0,P f,P b,P sd){int[] m=MT;q(v(-X,YF,z0),v(X,YF,z0),v(X,-6.2,z1),v(-X,-6.2,z1),9,4,f);q(v(X,YB,-2.6),v(-X,YB,-2.6),v(-X,-6.2,-2.6),v(X,-6.2,-2.6),9,3,b);flank(z(-6.2,z1,YF,z0),sd);q(v(-X,YB,K),v(X,YB,K),v(X,YF,z0),v(-X,YF,z0),9,5,all(m[0]));}
 static void fur(double y0,double y1,double f,double k,int h){P p=(i,j,w,hh)->FU[cl((j==0?3:2)-(hash(i,j,8)%3==0?1:0)+(hash(i,j,11)%5==0?1:0),0,4)],t=(i,j,w,hh)->j==hh-1&&hash(i,3,5)%2==0?0:p.at(i,j,w,hh);hex(y0,4.7,-k,f,y1,4.7,-k,f,10,h,6,t,t,t,p,null);}
 static void gorget(double zf){int[] m=MT;P f=steel(m,4.8,601,.8,-.6,-.4,0),p=(i,j,w,h)->j==h-1&&(i<2||i>w-3)?0:j==h-1||j==h-2&&(i<2||i>w-3)?BRS[5]:f.at(i,j,w,h);hex(-2.8,4.6,-2.95,zf,.55,4.6,-2.95,zf,10,4,6,p,f,p,all(m[5]),all(m[1]));}
 static void suit(int k){int[] m=MT;switch(k){
  case 1->{double r=.75;double[][] c={{TOP,2.5,0},{-3,3.05,.35},{-8.3,4.1,r},{YF,2.75,.35}};int[] hs={3,5,2};int row=0;P l=steel(m,4.1,811,.6,0,-.7,0);
   for(int s=1;s<4;s++){double[] a=c[s-1],b=c[s];int R=row,h=hs[s-1];boolean last=s==3;
    P lf=(i,j,w,hh)->{int J=j+R;if(J==0&&i>1)return 0;if(J==1&&i>1||J==0&&i==1)return m[5];if(last&&j==hh-1)return m[5];return i==3?m[6]:l.at(i,J,9,10);},rt=(i,j,w,hh)->{int J=j+R;if(J==0&&i<2)return 0;if(J==1&&i<2||J==0&&i==2)return m[5];if(last&&j==hh-1)return m[5];return i==0?tone(m,3.9):shade(l.at(i+5,J,9,10),.9);};
    q(v(-X,b[0],b[1]),v(0,b[0],b[1]+b[2]),v(0,a[0],a[1]+a[2]),v(-X,a[0],a[1]),4,h,lf);q(v(0,b[0],b[1]+b[2]),v(X,b[0],b[1]),v(X,a[0],a[1]),v(0,a[0],a[1]+a[2]),4,h,rt);row+=h;}
   flank(z(TOP,2.5,-3,3.05,-8.3,4.1,YF,2.75),steel(m,3.3,813,.3,-.3,-.3,0));back(steel(m,3.6,814,.5,0,-.7,.6),m);lid(2.75,m);}
  default->{P b=(i,j,w,h)->{int c=j%2;if(c==0)return i==1||i==w-2?BRS[6]:tone(m,5.3-Math.abs(i-(w-1)/2.)*.28+(hash(i,j,821)%3-1)*.2);return tone(m,2.1-(i==0||i==w-1?.6:0)+(hash(i,j,822)%3-1)*.2);};
   double[][] c={{TOP,2.5},{-4.6,3.15},{YF,2.65}};P up=neck((i,j,w,h)->j<3?steel(m,4.2,823,.5,0,-.7,0).at(i,j,w,h):b.at(i,j+1,w,h),m);
   q(v(-X,c[1][0],c[1][1]),v(X,c[1][0],c[1][1]),v(X,TOP,2.5),v(-X,TOP,2.5),9,5,up);q(v(-X,YF,c[2][1]),v(X,YF,c[2][1]),v(X,c[1][0],c[1][1]),v(-X,c[1][0],c[1][1]),9,6,b);
   P sb=(i,j,w,h)->j%2==0?tone(m,4.3):tone(m,1.8);flank(z(TOP,2.5,-4.6,3.15),(i,j,w,h)->j<3?tone(m,3.7+(hash(i,j,7)%3-1)*.3):sb.at(i,j+1,w,h));flank(z(-4.6,3.15,YF,2.65),sb);back((i,j,w,h)->j<3?tone(m,3.7+(hash(i,j,7)%3-1)*.3):b.at(i,j+1,w,h),m);lid(2.65,m);}}}
 static void kit(int k){int[] m=MT;switch(k){
  case 3->{P c=(i,j,w,h)->j%3==1&&i%2==1?MT[2]:tone(CL,3.3+(hash(i,j,711)%3-1)*.3-(i==0||i==w-1?.8:0)-(j%3==2?.7:0));
   P f=(i,j,w,h)->{int d=i-4;if(j==0&&Math.abs(d)<3||j==1&&Math.abs(d)<2||j==2&&d==0)return 0;if(d==0)return CL[0];if(Math.abs(d)==1)return j==3||j==5||j==7||j==9?(d<0?LT[5]:BRS[6]):tone(CL,2.4);return c.at(i,j,w,h);};
   shell(.42,-10.3,-8.7,2.45,2.6,hem(f,LT[4]),hem(c,LT[4]),hem(c,LT[3]),all(CL[3]),LT[0]);}
  case 4->{P c=(i,j,w,h)->{boolean ve=i==0||i==3||i==5||i==8,ho=j==2||j==5||j==6||j==9;if(j<2)return Math.abs(i-4)<3&&j==0?0:tone(GN,3.3);if(ve&&ho)return m[6];if(j==10)return GN[1];return j==10?tone(GN,1.6):tone(GN,(j==3||j==7?4.8:3.5)+(hash(i,j,731)%3-1)*.3);};
   P b=(i,j,w,h)->j<2?(i<2||i>6?GN[3]:0):i<3||i>5?tone(GN,3+(hash(i,j,732)%3-1)*.3):j==3||j==6||j==8?(i==4?BRS[5]:LT[4]):0;
   shell(.42,-10.3,-8.7,2.45,2.75,c,b,(i,j,w,h)->tone(GN,2.8+(hash(i,j,733)%3-1)*.3),null,GN[0]);}
  case 5->{shoulder(-1.9,2.9);P t=(i,j,w,h)->j==0?LT[4+i%2]:j%2==1?tone(m,(i+j/2)%2==0?5.5:3.6):((i+j/2)%2==0?RD[2]:tone(m,2.4));
   shell(-1.7,-10.3,-8.7,2.55,2.65,t,t,t,all(LT[5]),m[0]);}
  case 6->{P sc=(i,j,w,h)->{int x=(i+(j/2)%2*2)%3;return j%2==0?tone(MT,x==1?5.6:x==0?4.9:4.2):x==1?tone(MT,4.6):x==0?tone(MT,2.2):LT[2];},col=(i,j,w,h)->{int c=Math.abs(i-4);return j==0&&c<3?0:j==0||j==1&&c<3?LT[4]:j==h-1&&i%2==0?0:sc.at(i,j,w,h);};
   shell(.42,-10.6,-9,2.45,2.55,col,col,sc,all(LT[4]),LT[0]);}
  case 7->{P ma=(i,j,w,h)->ML[(i+j)%2==0?3:1];P f=(i,j,w,h)->{if(j==0&&Math.abs(i-4)<3)return 0;int c=i%5;boolean pl=i==1||i==2||i==4||i==6||i==7;if(j>0&&j<h-1&&pl)return j%2==1?(i==4?BRS[6]:m[6]):(i==4?BRS[3]:m[3]);return ma.at(i,j,w,h);};
   shell(.42,-10.3,-8.7,2.45,2.55,f,f,ma,ma,ML[0]);}
  case 9->{P l=(i,j,w,h)->tone(LT,3.7+(hash(i,j,751)%3-1)*.35-(i==0||i==w-1?.9:0));
   P f=(i,j,w,h)->{int d=Math.abs(i-4);if(j==0&&d<3)return 0;if(j==1&&d<3||j==0&&d==3)return LT[6];if(j==h-1)return LT[1];if(j==2&&d==3)return BRS[6];if(j==4||j==6||j==8)return d<4?LT[6]:LT[4];if(j==5||j==7||j==9)return d<4?LT[1]:LT[2];return l.at(i,j,w,h);};
   shell(.42,-10.3,-8.7,2.5,2.75,f,hem(neck(l,LT),LT[1]),(i,j,w,h)->i==2?(j%2==0?LT[6]:LT[1]):l.at(i,j,w,h),all(LT[4]),LT[0]);}}}
 static void plateBelly(){int[] m=MT;P u=steel(m,4.2,802,0,0,-.6,0);belly(-4.6,3,2.85,low((i,j,w,h)->j==0?(i==1||i==w-2?BRS[6]:tone(m,5.2)):u.at(i,j,w,h),m),low(steel(m,3.6,804,.9,0,-.3,0),m));}
 static void plateBellyBack(){int[] m=MT;double t=-4.6,zf=3;P u=steel(m,4.2,802,0,0,-.6,0),hd=(i,j,w,h)->j==0?(i==1||i==w-2?BRS[6]:tone(m,5.2)):u.at(i,j,w,h),bk=steel(m,3.8,806,.8,0,-.6,0);
   q(v(-X,YF,zf-.15),v(X,YF,zf-.15),v(X,t,zf),v(-X,t,zf),9,6,low(hd,m));q(v(-X,t,zf),v(X,t,zf),v(X,t,2.5),v(-X,t,2.5),9,1,all(m[6]));
   q(v(X,YB,-2.7),v(-X,YB,-2.7),v(-X,t,-2.7),v(X,t,-2.7),9,4,low(bk,m));flank(z(t,zf,YF,zf-.15),low(steel(m,3.6,804,.9,0,-.3,0),m));q(v(-X,YB,K),v(X,YB,K),v(X,YF,zf-.15),v(-X,YF,zf-.15),9,5,all(m[0]));}
 static void bandsBack(){int[] m=MT;P b=(i,j,w,h)->j%2==0?(i==1||i==w-2?BRS[6]:tone(m,5-Math.abs(i-(w-1)/2.)*.25)):tone(m,2);under2(3.05,2.75,b,low(steel(m,3.8,806,.8,0,-.6,0),m),(i,j,w,h)->tone(m,j%2==0?4.3:2));q(v(-X,-6.2,3.05),v(X,-6.2,3.05),v(X,-6.2,2.5),v(-X,-6.2,2.5),9,1,all(m[6]));}
 static void chestPlate(){int[] m=MT;P pl=steel(m,5,841,.5,-.8,-.4,0);slab(1,3.3,-5.7,-1.3,2.6,3.45,7,4,(i,j,w,h)->(i==0||i==w-1)&&(j==0||j==h-1)?BRS[6]:pl.at(i,j,w,h),all(m[6]));}
 static void brassEdge(){P b=(i,j,w,h)->BRASS[i%3==1?6:4];q(v(-4.5,-6.4,3),v(4.5,-6.4,3),v(4.5,-5.5,2.96),v(-4.5,-5.5,2.96),9,1,b);two(v(4.52,-6.4,3),v(4.52,-6.4,ZS),v(4.52,-5.5,ZS),v(4.52,-5.5,2.96),3,1,b);
   for(int g=-1;g<2;g+=2){double a=g<0?-4.5:3.7,c=a+.8;q(v(a,-5.5,2.96),v(c,-5.5,2.96),v(c,.42,2.6),v(a,.42,2.6),1,6,(i,j,w,h)->BRASS[5-j/3]);}q(v(-3.7,-1.5,2.68),v(3.7,-1.5,2.68),v(3.7,-.6,2.62),v(-3.7,-.6,2.62),7,1,b);}
 static void outerPlates(){int[] m=MT;P pl=steel(m,4.9,851,.6,-.8,-.5,0);for(int g=-1;g<2;g+=2){double a=g<0?-3.9:.7,b=a+3.2;bx(a,b,-5.3,-1.2,2.5,3.05,3,4,1,(i,j,w,h)->j==0&&i==1?BRS[6]:pl.at(i,j,w,h),all(m[6]),all(m[1]));}}
 static void mirror(){int[] m=MT;belts(2.4,-7);for(int g=-1;g<2;g+=2){slab(g,3.1,-8.9,-1.9,2.5,3.05,7,7,frame(shine(m,501)),all(BRS[4]));slab(g,1.35,-6.9,-3.9,3.05,3.5,3,3,(i,j,w,h)->i==1&&j==1?m[6]:tone(m,j==0?5.6:j==2?3.2:4.6),all(m[5]));}}
 static void mirrorHigh(){int[] m=MT;belts(2.4,-5);for(int g=-1;g<2;g+=2){slab(g,3.1,-6.6,-1.1,2.5,3.05,7,6,frame(shine(m,501)),all(BRS[4]));slab(g,1.35,-5.1,-2.6,3.05,3.5,3,3,(i,j,w,h)->i==1&&j==1?m[6]:tone(m,j==0?5.6:j==2?3.2:4.6),all(m[5]));}}
 static void mirrorLow(boolean bands){int[] m=MT;slab(1,3.3,-10.3,-6.9,2.5,3.05,7,3,(i,j,w,h)->bands?(j%2==0?(i==1||i==w-2?BRS[6]:tone(m,5)):tone(m,2)):i==0||i==w-1||j==0||j==h-1?BRS[j==0?6:4]:tone(m,i%2==0?5.4:3.8),all(BRS[4]));}

 static void overBelly(boolean bands){int[] m=MT;P u=steel(m,4.2,802,0,0,-.6,0),f=bands?(i,j,w,h)->j%2==0?(i==1||i==w-2?BRS[6]:tone(m,5-Math.abs(i-(w-1)/2.)*.25)):tone(m,2):low((i,j,w,h)->j==0?(i==1||i==w-2?BRS[6]:tone(m,5.2)):u.at(i,j,w,h),m);
  P s=bands?(i,j,w,h)->tone(m,j%2==0?4.3:2):low(steel(m,3.6,804,.9,0,-.3,0),m);hex(-10.5,4.62,1,3.05,-6.5,4.62,1,3.1,9,4,2,f,s,null,all(m[6]),all(m[0]));}
 static void overChest(double z){int[] m=MT;P pl=steel(m,5,841,.5,-.8,-.4,0);slab(1,3.3,-5.9,-1.5,2.5,z,7,4,(i,j,w,h)->(i==0||i==w-1)&&(j==0||j==h-1)?BRS[6]:pl.at(i,j,w,h),all(m[6]));}
 static void bigPlates(){int[] m=MT;P pl=(i,j,w,h)->j==0?tone(m,5.6):tone(m,3.9-(i==w-1?.5:0));for(int g=-1;g<2;g+=2)for(int n=0;n<3;n++){double a=g<0?-3.7:.25,y=-3.6-n*2.35;bx(a,a+3.45,y,y+1.9,2.5,3,3,2,1,pl,all(m[6]),all(m[1]));}
  for(int n=0;n<2;n++){double y=-4.2-n*2.7;bx(-3.3,3.3,y,y+2.1,-3,-2.5,7,2,1,pl,all(m[6]),all(m[1]));}}
 static void overMirror(){int[] m=MT;for(int g=-1;g<2;g+=2){slab(g,2.75,-6.9,-1.8,2.5,3.25,6,5,frame(shine(m,501)),all(BRS[4]));slab(g,1.1,-5.3,-3.3,3.25,3.65,2,2,(i,j,w,h)->tone(m,j==0?5.8:3.6),all(m[5]));}}
 static void over(double chest){only("belly_plate",()->overBelly(false));only("belly_bands",()->overBelly(true));if(chest>0)only("reinforced",()->overChest(chest));only("mirror",Breastplates::overMirror);}

 static void adds(double fur, double gorget) { only("fur", () -> fur(-2.6, .5, fur, 3, 3)); only("gorget", () -> gorget(gorget)); }
 static void chest(int k) {
  switch (k) {
   case 0 -> {
    only("!back", Breastplates::front); only("back", Breastplates::whole);
    only("belly_plate,!back", Breastplates::plateBelly); only("belly_plate,back", Breastplates::plateBellyBack);
    only("belly_bands,!back", Breastplates::bands); only("belly_bands,back", Breastplates::bandsBack);
    only("reinforced", Breastplates::chestPlate); only("edge", Breastplates::brassEdge); adds(3.2, 3.1);
   }
   case 1 -> { suit(1); adds(3.6, 3.5); }
   case 2 -> { suit(2); only("reinforced", () -> overChest(3.75)); adds(3.2, 3.1); }
   case 3 -> { kit(3); only("reinforced", Breastplates::outerPlates); over(0); adds(3.15, 3.1); }
   case 7 -> { kit(7); only("reinforced", Breastplates::bigPlates); over(0); adds(3.1, 3.1); }
   case 8 -> {
    only("!belly_plate,!belly_bands", Breastplates::mirror);
    for (String low : new String[] {"belly_plate", "belly_bands"}) { only(low + "~", Breastplates::mirrorHigh); only(low, () -> mirrorLow(low.equals("belly_bands"))); }
    adds(3.3, 3.2);
   }
   case 9 -> { kit(9); over(3.45); adds(3.1, 3.1); }
   default -> { kit(k); over(3.4); adds(3.1, 3.1); }
  }
 }

 static BufferedImage draw(int k, boolean rusty, List<int[][]> at) {
  fs.clear();
  chest(k);
  if (at.isEmpty()) at.add(pack(128));
  BufferedImage skin = paint(at.get(0), false);
  if (rusty) for (int y = 0; y < skin.getHeight(); y++) for (int x = 0; x < skin.getWidth(); x++) {
   int c = skin.getRGB(x, y), r = c >> 16 & 255, b = c & 255;
   if (c >>> 24 > 0 && Math.abs(r - b) < 36 && metal(c)) skin.setRGB(x, y, rust(c, x, y, k));
  }
  return skin;
 }
 static boolean metal(int c) { for (int[] other : new int[][] {LT, RD, FU, CL, GN, BRASS}) for (int o : other) if (o == c) return false; return true; }

 static void grey(int[] ramp) { for (int i = 0; i < ramp.length; i++) { int g = (int) (255 * (.45 + .55 * i / (ramp.length - 1))); ramp[i] = 0xff000000 | g << 16 | g << 8 | g; } }

 static BufferedImage[] split(BufferedImage skin, BufferedImage grey, BufferedImage dark) {
  var dye = new BufferedImage(skin.getWidth(), skin.getHeight(), BufferedImage.TYPE_INT_ARGB);
  var rest = new BufferedImage(skin.getWidth(), skin.getHeight(), BufferedImage.TYPE_INT_ARGB);
  for (int y = 0; y < skin.getHeight(); y++) for (int x = 0; x < skin.getWidth(); x++)
   if (grey.getRGB(x, y) != dark.getRGB(x, y)) dye.setRGB(x, y, grey.getRGB(x, y)); else rest.setRGB(x, y, skin.getRGB(x, y));
  return new BufferedImage[] {dye, rest};
 }

 static final Map<String, String[]> ICON = new java.util.LinkedHashMap<>();
 static {
  ICON.put("cuirass", new String[] {"................", "................", "...s........s...", "...s........s...", "..253......352..", "..2643....3542..", "..265444444352..", "..265544443332..", "..255544433322..", "..145544433321..", "..166666666651..", "................", "................", "................", "................", "................"});
  ICON.put("peascod_cuirass", new String[] {"................", "...5........4...", "..265......352..", "..2653....3532..", "..265544443332..", "..266555433322..", "..256655433322..", "..255665433322..", "..245566433321..", "...2556653322...", "...1455664321...", "....14556521....", ".....145521.....", "......1661......", "................", "................"});
  ICON.put("banded_cuirass", new String[] {"................", "...5........4...", "..265......352..", "..2654....4432..", "..265554444332..", "..265554433332..", "..111111111111..", "..265554443332..", "..111111111111..", "..265554443332..", "..111111111111..", "..255554443322..", "..111111111111..", "...2554443322...", "...1666666651...", "................"});
  ICON.put("brigandine", new String[] {"................", "...cC......Cc...", "..cCCc....cCCc..", "..CCCCc..cCCCc..", "..C5C5CddC5C5c..", "..CCCCCddCCCCc..", "..CCCCcddcCCCc..", "..C5C5CddC5C5c..", "..CCCCCddCCCCc..", "..CCCCcddcCCCc..", "..C5C5CddC5C5c..", "..CCCCCddCCCcd..", "..cccccddccccd..", "..llLlLllLlLll..", "................", "................"});
  ICON.put("coat_of_plates", new String[] {"................", "...Gg......gG...", "..gGGg....gGGg..", "..GGGGggggGGGg..", "..G6GG6GG6GG6g..", "..GGGGGGGGGGGg..", "..G6GG6GG6GG6g..", "..gggggggggggg..", "..G6GG6GG6GG6g..", "..GGGGGGGGGGGg..", "..G6GG6GG6GG6g..", "..gggggggggggg..", "..G6GG6GG6GG6g..", "..gggggggggggg..", "................", "................"});
  ICON.put("lamellar", new String[] {"................", "...l........l...", "...L........L...", "..LlLlLlLlLlLl..", "..535353535343..", "..r2r2r2r2r2r2..", "..353535353534..", "..2r2r2r2r2r2r..", "..535353535343..", "..r2r2r2r2r2r2..", "..353535353534..", "..2r2r2r2r2r2r..", "..535353534343..", "..121212121212..", "................", "................"});
  ICON.put("scale_armor", new String[] {"................", "...lL......Ll...", "..lLLl....lLLl..", "..LLlLLLLLLlLl..", "..465465465354..", "..12l12l12l12l..", "..546546546435..", "..l12l12l12l12..", "..465465465354..", "..12l12l12l12l..", "..546546546435..", "..l12l12l12l12..", "..465465465354..", "...5..5..5..5...", "................", "................"});
  ICON.put("bekhterets", new String[] {"................", "...nm......mn...", "..mnmn....nmnm..", "..nmnmnmnmnmnm..", "..m66m55m55m44..", "..n33n33n22n22..", "..m66m55m55m44..", "..n33n33n22n22..", "..m66m55m55m44..", "..n33n33n22n22..", "..m66m55m55m44..", "..n33n33n22n22..", "..m55m55m44m44..", "..nmnmnmnmnmnm..", "................", "................"});
  ICON.put("mirror_armor", new String[] {"................", "................", "....s......s....", "....s......s....", "...2333333332...", "...2655444331...", "...2564444331...", "...2546666331...", ".ss2446553331ss.", "...2446533321...", "...2443333321...", "...2333333321...", "...1111111111...", "................", "................", "................"});
  ICON.put("cuir_bouilli_cuirass", new String[] {"................", "...Ll......lL...", "..lLLl....lLLl..", "..LLLLl..lLLLl..", "..LYLLLLLLLYLl..", "..LLLLLLLLLLLl..", "..LMMMMMMMMMLl..", "..kkkkkkkkkkkk..", "..LMMMMMMMMMLl..", "..kkkkkkkkkkkk..", "..LMMMMMMMMMLl..", "..kkkkkkkkkkkk..", "..LLLLLLLLLLll..", "..kkkkkkkkkkkk..", "................", "................"});
  ICON.put("back", new String[] {"................", "................", "................", "....11111111....", ".....122221.....", "......1221......", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................"});
  ICON.put("belly_plate", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "...2554443321...", "...2544433221...", "...1666666651...", "................", "................"});
  ICON.put("belly_bands", new String[] {"................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................", "...1111111111...", "...2555444332...", "...1111111111...", "...2444333221...", "................"});
  ICON.put("reinforced", new String[] {"................", "................", "................", "................", "................", "................", ".....466665.....", ".....454443.....", ".....454433.....", ".....333322.....", "................", "................", "................", "................", "................", "................"});
  ICON.put("plates_reinforced", new String[] {"................", "................", "................", "................", "...4664..4664...", "...4543..4543...", "...4543..4543...", "...3322..3322...", "................", "................", "................", "................", "................", "................", "................", "................"});
  ICON.put("mirror", new String[] {"................", "................", "................", "................", "....33333332....", "....36665531....", "....36554431....", "....35546331....", "....34433321....", "....11111111....", "................", "................", "................", "................", "................", "................"});
  ICON.put("edge", new String[] {"................", "................", "................", "................", "..Y..........B..", "..B..........a..", "..B..........a..", "..B..........a..", "..B..........a..", "..B..........a..", "..BYYBBBBBBBaa..", "................", "................", "................", "................", "................"});
  ICON.put("fur", new String[] {"................", "...fF......Ff...", "..fFFf....fFFf..", "..FfFFfFfFFfFf..", "..fFfFFfFFfFff..", "...f..f.f...f...", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................"});
  ICON.put("gorget", new String[] {"................", "....46666654....", "....35444432....", "...2544444332...", "...1554444321...", "...1666666651...", "................", "................", "................", "................", "................", "................", "................", "................", "................", "................"});
  ICON.put("peascod_plate", new String[] {"................", "...5........4...", "..265......352..", "..2653....3532..", "..265544443332..", "..266555433322..", "..256655433322..", "..255665433322..", "..245566433321..", "...2556653322...", "...1455664321...", "....14556521....", ".....145521.....", "......1661......", "................", "................"});
  ICON.put("mirror_plate", new String[] {"................", "................", "................", "...2333333332...", "...2655444331...", "...2564444331...", "...2546666331...", "...2446553331...", "...2446533321...", "...2443333321...", "...2333333321...", "...1111111111...", "................", "................", "................", "................"});
  ICON.put("lames", new String[] {"................", "................", "................", "...566..........", "...54366........", "...54354.566....", "...54354.543....", "...32354.54366..", ".....32.543.54..", "..566...322.54..", "..543.566...54..", "..543.543.3.32..", "..543.543.......", "..322.322.......", "................", "................"});
 }
 static BufferedImage sketch(String name, boolean rusty, int seed) {
  var img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
  String[] rows = ICON.get(name);
  for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
   char c = rows[y].charAt(x);
   if (c == '.') continue;
   int p = switch (c) {
    case 'l' -> LT[2]; case 'L' -> LT[4]; case 'M' -> LT[6]; case 'k' -> LT[1]; case 's' -> LT[y % 2 == 0 ? 4 : 2];
    case 'c' -> CL[2]; case 'C' -> CL[hash(x, y, 5) % 4 == 0 ? 3 : 4]; case 'd' -> CL[0];
    case 'g' -> GN[2]; case 'G' -> GN[hash(x, y, 6) % 4 == 0 ? 3 : 4]; case 'r' -> RD[hash(x, y, 4) % 2 + 1];
    case 'f' -> FU[1 + hash(x, y, 3) % 2]; case 'F' -> FU[3]; case 'm' -> ML[1]; case 'n' -> ML[3];
    case 'a' -> BRASS[2]; case 'B' -> BRASS[4]; case 'Y' -> BRASS[6];
    default -> MT[c - '0'];
   };
   img.setRGB(x, y, rusty && c > '0' && c <= '6' ? rust(p, x, y, seed) : p);
  }
  return img;
 }

 static String json(String... models) { return "{ \"model\": { \"type\": \"minecraft:composite\", \"models\": [ " + String.join(", ", models) + " ] } }\n"; }
 static void parts(List<String> all, String chest) {
  all.add(fitted("belly_plate", "chest_belly_plate"));
  all.add(fitted("belly_bands", "chest_belly_bands"));
  all.add(fitted("reinforced", "chest_" + chest));
  all.add(fitted("mirror", "chest_mirror"));
  all.add(fitted("gorget", "chest_gorget"));
  all.add(when("fur", "true", "chest_fur"));
 }
 static String dyed(String id) {
  return "{ \"type\": \"minecraft:condition\", \"property\": \"minecraft:has_component\", \"component\": \"minecraft:dyed_color\", \"on_true\": { \"type\": \"minecraft:composite\", \"models\": [ " + model(id + "_trim")
    + ", { \"type\": \"minecraft:model\", \"model\": \"epos:item/" + id + "_dye\", \"tints\": [ { \"type\": \"minecraft:dye\", \"default\": -1 } ] } ] }, \"on_false\": " + model(id) + " }";
 }

 public static void main(String[] args) throws Exception {
  Path assets = Path.of("src/main/resources/assets/epos"), worn = assets.resolve("textures/entity/worn"), items = assets.resolve("textures/item"), models = assets.resolve("models/item");
  int[] brs = {0xff1b1f25,0xff272d35,0xff333b45,0xff414b56,0xff515d69,0xff67747f,0xff85929c};
  place = "body";
  span = "";
  for (int m = 0; m < METALS.length; m++) {
   MT = RAMPS[m];
   for (int i = 0; i < 7; i++) BRS[i] = m == 0 ? brs[i] : shade(MT[i], .74);
   ML = mailOf(METALS[m]);
   boolean rusty = METALS[m].equals("rusty_iron");
   for (String add : new String[] {"back", "belly_plate", "belly_bands", "reinforced", "plates_reinforced", "mirror", "gorget"}) {
    save(sketch(add, rusty, 3), items.resolve(METALS[m] + "_chest_" + add + ".png"));
    flat(models, METALS[m] + "_chest_" + add, METALS[m] + "_chest_" + add);
   }
   for (String part : new String[] {"peascod_plate", "mirror_plate", "lames"}) {
    save(sketch(part, rusty, 4), items.resolve(METALS[m] + "_" + part + ".png"));
    if (METALS[m].equals("iron")) { save(grey(sketch(part, false, 4)), items.resolve("metal_base/" + part + ".png")); flat(models.resolve("metal_base"), part, "metal_base/" + part); }
   }
   for (int k = 0; k < CHESTS.length; k++) {
    boolean leather = k == 9;
    String id = METALS[m] + "_" + CHESTS[k];
    List<int[][]> at = new ArrayList<>();
    BufferedImage skin = draw(k, rusty, at), icon = sketch(CHESTS[k], rusty, k);
    save(skin, worn.resolve(id + ".png"));
    save(stain(skin, new int[] {0xff4a3826, 0xff5a4630, 0xff3b2c1d}, 6, 51), worn.resolve(id + "_dirt.png"));
    save(stain(skin, new int[] {0xff5e1210, 0xff74181a, 0xff470c0c}, 4, 77), worn.resolve(id + "_blood.png"));
    if (!leather) save(icon, items.resolve(id + ".png"));
    if (m == 0) mesh(assets.resolve("worn_mesh/" + CHESTS[k] + ".json"), at.get(0));
    String base = model(id);
    if (DYED[k] != null) {
     int[] ramp = DYED[k], kept = ramp.clone();
     grey(ramp);
     BufferedImage grey = draw(k, rusty, at), greyIcon = sketch(CHESTS[k], rusty, k);
     for (int i = 0; i < ramp.length; i++) ramp[i] = 0xff00ff00 | i;
     BufferedImage dark = draw(k, rusty, at), darkIcon = sketch(CHESTS[k], rusty, k);
     System.arraycopy(kept, 0, ramp, 0, kept.length);
     BufferedImage[] big = split(skin, grey, dark), small = split(icon, greyIcon, darkIcon);
     save(big[0], worn.resolve(id + "_dye.png"));
     save(big[1], worn.resolve(id + "_trim.png"));
     if (!leather) {
      save(small[0], items.resolve(id + "_dye.png"));
      save(small[1], items.resolve(id + "_trim.png"));
      flat(models, id + "_dye", id + "_dye");
      flat(models, id + "_trim", id + "_trim");
      base = dyed(id);
     }
    }
    if (m == 0) part(items, models, CHESTS[k] + "_ornament", trimmed(icon, 2, 15));
    if (leather) {
     if (METALS[m].equals("iron")) {
      save(icon, items.resolve(CHESTS[k] + ".png"));
      for (String layer : new String[] {"", "_dirt", "_blood", "_dye", "_trim"}) Files.copy(worn.resolve(id + layer + ".png"), worn.resolve(CHESTS[k] + layer + ".png"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      List<String> all = new ArrayList<>(List.of("{ \"type\": \"minecraft:model\", \"model\": \"epos:item/" + CHESTS[k] + "\", \"tints\": [ { \"type\": \"minecraft:dye\", \"default\": -1 } ] }"));
      all.add(trim(CHESTS[k]));
      parts(all, "reinforced");
      Files.writeString(assets.resolve("items/" + CHESTS[k] + ".json"), json(all.toArray(new String[0])));
     }
     continue;
    }
    if (METALS[m].equals("iron") && k > 0) { save(grey(icon), items.resolve("metal_base/" + CHESTS[k] + ".png")); flat(models.resolve("metal_base"), CHESTS[k], "metal_base/" + CHESTS[k]); }
    List<String> all = new ArrayList<>();
    if (k == 0) all.add(fitted("back", "chest_back"));
    all.add(base);
    all.add(trim(CHESTS[k]));
    if (k == 0) all.add(when("edging", "\"brass\"", "chest_edge"));
    parts(all, k == 3 || k == 7 ? "plates_reinforced" : "reinforced");
    Files.writeString(assets.resolve("items/" + id + ".json"), json(all.toArray(new String[0])));
   }
  }
  for (String add : new String[] {"edge", "fur"}) { save(sketch(add, false, 3), items.resolve("chest_" + add + ".png")); flat(models, "chest_" + add, "chest_" + add); }
  System.out.println("breastplates: " + CHESTS.length);
 }
}
