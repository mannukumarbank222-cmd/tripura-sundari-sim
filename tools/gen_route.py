# Generates RouteData.java from verified timetable data.
# Halts / times / km / platforms: erail.in/train-enquiry/14619 (matches confirmtkt.com/train-schedule/14619).
# Passing (non-stop) stations: railjournal.in/Trains/14619 ; their positions are mapped proportionally
# between the two neighbouring halts (railjournal km scale differs slightly from erail).

halts = [
 # code, english, hindi, km(erail), arr, dep, day(of arrival), pf, rj_km, size(1..3)
 ("AGTL","Agartala","अगरतला",0,None,"15:00",1,1,0.0,3),
 ("ABSA","Ambassa","अम्बासा",67,"16:08","16:10",1,1,67.18,1),
 ("DMR","Dharmanagar","धर्मनगर",140,"17:38","17:40",1,1,140.02,2),
 ("PTKD","Patharkandi","पाथरकांदी",174,"18:08","18:10",1,1,175.55,1),
 ("NKMG","New Karimganj","न्यू करीमगंज",204,"18:50","18:52",1,1,205.21,1),
 ("BPB","Badarpur Jn","बदरपुर जंक्शन",221,"19:15","19:25",1,1,225.66,2),
 ("NHLG","New Haflong","न्यू हाफलोंग",292,"21:15","21:20",1,1,296.82,1),
 ("LMG","Lumding Jn","लमडिंग जंक्शन",390,"00:45","01:00",2,3,395.46,2),
 ("HJI","Hojai","होजाई",435,"02:05","02:07",2,1,440.38,1),
 ("JID","Jagi Road","जागीरोड",514,"03:10","03:12",2,1,518.95,1),
 ("GHY","Guwahati","गुवाहाटी",571,"05:45","06:00",2,4,576.27,3),
 ("GLPT","Goalpara Town","गोआलपाड़ा टाउन",699,"08:00","08:02",2,1,707.13,1),
 ("NBQ","New Bongaigaon","न्यू बोंगाईगांव",779,"09:10","09:20",2,6,758.62,2),
 ("NJP","New Jalpaiguri","न्यू जलपाईगुड़ी",1030,"13:35","13:45",2,6,1012.85,3),
 ("KNE","Kishanganj","किशनगंज",1118,"14:48","14:50",2,2,1100.16,2),
 ("KIR","Katihar Jn","कटिहार जंक्शन",1214,"17:10","17:20",2,5,1198.18,2),
 ("BJU","Barauni Jn","बरौनी जंक्शन",1393,"20:05","20:15",2,6,1377.64,2),
 ("PPTA","Patliputra","पाटलिपुत्र",1502,"22:25","22:35",2,2,1486.32,2),
 ("DDU","Pt. Deen Dayal Upadhyaya Jn","पं. दीनदयाल उपाध्याय जंक्शन",1710,"01:48","01:55",3,4,1690.02,3),
 ("PRYJ","Prayagraj Jn","प्रयागराज जंक्शन",1862,"04:00","04:05",3,1,1842.91,3),
 ("GOY","Govindpuri (Kanpur)","गोविंदपुरी (कानपुर)",2058,"06:30","06:35",3,1,2040.29,1),
 ("NDLS","New Delhi","नई दिल्ली",2493,"12:50","13:05",3,6,2477.22,3),
 ("SSB","Shakurbasti","शकूरबस्ती",2504,"13:30","13:32",3,5,2488.58,1),
 ("ROK","Rohtak Jn","रोहतक जंक्शन",2564,"14:23","14:25",3,2,2548.30,2),
 ("BNWC","Bhiwani City","भिवानी सिटी",2608,"14:52","14:54",3,1,2592.50,1),
 ("HNS","Hansi","हांसी",2650,"15:44","15:46",3,1,2633.19,1),
 ("HSR","Hisar","हिसार",2673,"16:20","16:30",3,1,2656.30,2),
 ("ADR","Mandi Adampur","मंडी आदमपुर",2702,"16:55","16:57",3,1,2685.38,1),
 ("SSA","Sirsa","सिरसा",2755,"18:15","18:20",3,2,2738.04,2),
 ("KNL","Kalanwali","कालांवाली",2788,"18:50","18:52",3,1,2771.21,1),
 ("BTI","Bathinda Jn","बठिंडा जंक्शन",2830,"20:25","20:40",3,1,2813.63,2),
 ("KKP","Kot Kapura Jn","कोटकपूरा जंक्शन",2873,"21:15","21:17",3,1,2856.10,1),
 ("FDK","Faridkot","फ़रीदकोट",2885,"21:37","21:39",3,1,2868.70,1),
 ("FZR","Firozpur Cantt","फ़िरोज़पुर कैंट",2918,"22:55",None,3,1,2900.98,2),
]
# Hindi spoken form (for TTS) where the written board form reads oddly
spoken = {"DDU":"पंडित दीनदयाल उपाध्याय जंक्शन","GOY":"गोविंदपुरी कानपुर","FZR":"फ़िरोज़पुर कैंट"}

passing = [ # rj_km, code, english, hindi
 (4.25,"JGNR","Jogendranagar","जोगेंद्रनगर"),(17.40,"JRNA","Jirania","जिरानिया"),(37.83,"TLMR","Teliamura","तेलियामुड़ा"),(48.51,"MGKM","Mungiakami","मुंगियाकामी"),
 (86.98,"MANU","Manu","मनु"),(107.65,"KUGT","Kumarghat","कुमारघाट"),(117.55,"PEC","Pencharthal","पेंचारथल"),(128.97,"PASG","Panisagar","पानीसागर"),
 (152.47,"CBZ","Churaibari","चुराईबाड़ी"),(171.37,"KKGT","Kalkalighat","कलकलीघाट"),
 (183.71,"BRGM","Baraigram Jn","बराईग्राम जंक्शन"),(190.94,"NLBR","Nilambazar","निलामबाज़ार"),
 (211.42,"CGX","Chargola","चरगोला"),(217.44,"BXG","Bhanga","भांगा"),
 (236.76,"HLX","Hilara","हिलारा"),(245.92,"CNE","Chandranathpur","चंद्रनाथपुर"),(254.80,"DCA","Damchara","दामछड़ा"),(263.31,"BXK","Bandarkhal","बंदरखाल"),(267.73,"DTC","Ditokcherra","दितोकछेड़ा"),(275.98,"NHGJ","New Harangajao","न्यू हरंगाजाओ"),(285.62,"JGLP","Jatinga Lumpur","जटिंगा लुमपुर"),
 (306.55,"MXR","Mahur","माहुर"),(312.10,"PDJ","Phiding","फिडिंग"),(331.30,"MBG","Maibang","माईबांग"),(348.07,"DKE","Dihakho","दिहाखो"),(356.37,"LGT","Langting","लांगटिंग"),(375.48,"HTL","Hatikhali","हातीखली"),(385.47,"MYD","Manderdisa","मंडेरदिसा"),
 (420.51,"HWX","Habaipur","हबाईपुर"),(426.01,"LKA","Lanka","लंका"),
 (456.81,"JMK","Jamunamukh","जमुनामुख"),(467.74,"KWM","Kampur","कामपुर"),(484.96,"CPK","Chaparmukh Jn","चापरमुख जंक्शन"),(500.20,"DML","Dharamtul","धरमतुल"),
 (542.46,"DGU","Digaru","डिगारू"),(567.65,"NNGE","Narangi","नारंगी"),(571.15,"NMY","Noonmati","नूनमाटी"),
 (582.75,"KYQ","Kamakhya","कामाख्या"),(595.85,"AZA","Azara","आज़ारा"),(607.20,"MRZA","Mirza","मिर्ज़ा"),(622.74,"CGON","Chaygaon","छयगांव"),(639.42,"BOKO","Boko","बोको"),(686.62,"DDNI","Dudhnoi","दुधनोई"),(697.89,"KRNI","Krishnai","कृष्णाई"),
 (714.74,"PNVT","Pancharatna","पंचरत्न"),(725.33,"JPZ","Jogighopa","जोगीघोपा"),(741.14,"AYU","Abhayapuri Asam","अभयापुरी असम"),
 (773.78,"BSGN","Basugaon","बासुगांव"),(789.82,"KOJ","Kokrajhar","कोकराझार"),(799.66,"FKM","Fakiragram Jn","फकीराग्राम जंक्शन"),(822.66,"GOGH","Gossaigaon Hat","गोसाईगांव हाट"),(868.21,"NOQ","New Alipurduar","न्यू अलीपुरद्वार"),(886.67,"NCB","New Cooch Behar","न्यू कूचबिहार"),(924.79,"FLK","Falakata","फालाकाटा"),(947.48,"DQG","Dhupguri","धूपगुड़ी"),(967.63,"NMX","New Maynaguri","न्यू मयनागुड़ी"),(979.25,"JPE","Jalpaiguri Road","जलपाईगुड़ी रोड"),(994.52,"BLK","Belakoba","बेलाकोबा"),
 (1034.24,"CAT","Chattar Hat","छत्तर हाट"),(1069.43,"AUB","Aluabari Road","अलुआबाड़ी रोड"),(1091.72,"PJP","Panjipara","पांजीपाड़ा"),
 (1128.37,"DLK","Dalkhola","डालखोला"),(1157.42,"BOE","Barsoi Jn","बारसोई जंक्शन"),(1166.92,"SRI","Salmari","सालमारी"),
 (1237.36,"KUE","Kursela","कुरसेला"),(1255.09,"NNA","Naugachia","नवगछिया"),(1270.96,"THB","Thana Bihpur Jn","थाना बिहपुर जंक्शन"),(1313.18,"MNE","Mansi Jn","मानसी जंक्शन"),(1321.92,"KGG","Khagaria Jn","खगड़िया जंक्शन"),(1335.12,"SKJ","Sahibpur Kamal Jn","साहेबपुर कमाल जंक्शन"),(1362.29,"BGS","Begusarai","बेगूसराय"),(1369.31,"TIL","Tilrath","तिलरथ"),
 (1385.16,"TGA","Teghra","तेघड़ा"),(1394.16,"BCA","Bachhwara Jn","बछवाड़ा जंक्शन"),(1414.80,"MOG","Mohiuddinnagar","मोहिउद्दीननगर"),(1427.62,"SPP","Shahpur Patoree","शाहपुर पटोरी"),(1435.26,"MNO","Mehnar Road","महनार रोड"),(1445.35,"DES","Desari","देसरी"),(1465.47,"HJP","Hajipur Jn","हाजीपुर जंक्शन"),(1471.05,"SEE","Sonpur","सोनपुर"),
 (1492.22,"DNR","Danapur","दानापुर"),(1509.66,"BTA","Bihta","बिहटा"),(1517.99,"KWR","Koelwar","कोइलवर"),(1531.61,"ARA","Ara","आरा"),(1553.10,"BEA","Bihiya","बिहिया"),(1567.58,"RPR","Raghunathpur","रघुनाथपुर"),(1583.92,"DURE","Dumraon","डुमरांव"),(1600.24,"BXR","Buxar","बक्सर"),(1611.10,"CSA","Chausa","चौसा"),(1620.66,"GMR","Gahmar","गहमर"),(1636.41,"DLN","Dildarnagar Jn","दिलदारनगर जंक्शन"),(1649.96,"ZNA","Zamania","ज़मानिया"),(1675.98,"SLD","Sakaldiha","सकलडीहा"),
 (1722.14,"CAR","Chunar","चुनार"),(1753.22,"MZP","Mirzapur","मिर्ज़ापुर"),(1760.58,"BDL","Vindhyachal","विंध्याचल"),(1788.14,"MNF","Manda Road","मांडा रोड"),(1804.64,"MJA","Meja Road","मेजा रोड"),(1824.80,"KCN","Karchana","करछना"),(1835.47,"NYN","Naini","नैनी"),
 (1846.60,"SFG","Subedarganj","सूबेदारगंज"),(1860.35,"MRE","Manauri","मनौरी"),(1899.75,"SRO","Sirathu","सिराथू"),(1925.05,"KGA","Khaga","खागा"),(1959.56,"FTP","Fatehpur","फ़तेहपुर"),(1990.88,"BKO","Bindki Road","बिंदकी रोड"),(2025.51,"CHK","Chakeri","चकेरी"),
 (2047.69,"PNKD","Panki Dham","पनकी धाम"),(2080.73,"RURA","Rura","रूरा"),(2099.56,"JJK","Jhinjhak","झींझक"),(2119.56,"PHD","Phaphund","फफूंद"),(2155.93,"BNT","Bharthana","भरथना"),(2175.79,"ETW","Etawah Jn","इटावा जंक्शन"),(2191.94,"JGR","Jaswantnagar","जसवंतनगर"),(2231.16,"SKB","Shikohabad Jn","शिकोहाबाद जंक्शन"),(2251.16,"FZD","Firozabad","फ़िरोज़ाबाद"),(2267.65,"TDL","Tundla Jn","टूंडला जंक्शन"),(2315.52,"HRS","Hathras Jn","हाथरस जंक्शन"),(2345.66,"ALJN","Aligarh Jn","अलीगढ़ जंक्शन"),(2388.96,"KRJ","Khurja Jn","खुर्जा जंक्शन"),(2434.82,"DER","Dadri","दादरी"),(2451.68,"GZB","Ghaziabad","गाज़ियाबाद"),(2458.40,"SBB","Sahibabad","साहिबाबाद"),(2464.18,"ANVR","Anand Vihar","आनंद विहार"),(2474.60,"TKJ","Tilak Bridge","तिलक ब्रिज"),
 (2478.85,"DSB","Sadar Bazar","सदर बाज़ार"),(2481.34,"DKZ","Delhi Kishanganj","दिल्ली किशनगंज"),(2484.28,"DBSI","Dayabasti","दयाबस्ती"),
 (2495.58,"NNO","Nangloi","नांगलोई"),(2508.14,"BGZ","Bahadurgarh","बहादुरगढ़"),(2525.98,"SPZ","Sampla","सांपला"),(2536.43,"KRZ","Kharawar","खरावड़"),
 (2562.40,"LHLL","Lahli","लाहली"),(2568.65,"KLNK","Kalanaur Kalan","कलानौर कलां"),(2584.10,"BMLL","Bamla","बामला"),
 (2596.30,"BNW","Bhiwani Jn","भिवानी जंक्शन"),(2614.26,"BWK","Bawani Khera","बवानी खेड़ा"),(2623.47,"JKZ","Jitakheri","जीताखेड़ी"),
 (2645.66,"STD","Satrod","सातरोड"),(2672.30,"JKHI","Jakhod Khera","जाखोद खेड़ा"),
 (2702.42,"BHT","Bhattu","भट्टू"),(2713.46,"DING","Ding","डिंग"),(2723.24,"SHN","Suchan Kotli","सुचान कोटली"),
 (2756.07,"BGD","Bara Gudah","बड़ा गुढ़ा"),(2785.27,"RMN","Raman","रामां"),(2797.04,"SGA","Shergarh","शेरगढ़"),
 (2825.65,"GNA","Goneana","गोनियाना"),(2840.02,"GJUT","Gangsar Jaitu","गंगसर जैतो"),(2860.18,"GZS","Sandhwan","संधवां"),
 (2881.93,"GHA","Golewala","गोलेवाला"),(2891.33,"KBU","Kasu Begu","कासू बेगू"),
]
bridges = [ # rj_km centre, length m, english, hindi
 (227.5,500,"Barak River","बराक नदी"),(285.0,250,"Jatinga River","जटिंगा नदी"),(719.5,2300,"Brahmaputra (Naranarayan Setu)","ब्रह्मपुत्र नदी (नरनारायण सेतु)"),
 (890.5,600,"Torsa River","तोरसा नदी"),(974.6,1000,"Teesta River","तीस्ता नदी"),(1015.0,450,"Mahananda River","महानंदा नदी"),
 (1240.0,1500,"Kosi River","कोसी नदी"),(1468.2,1100,"Gandak River","गंडक नदी"),(1479.0,4500,"Ganga (Digha-Sonpur Setu)","गंगा नदी (दीघा-सोनपुर सेतु)"),
 (1519.8,1400,"Son River (Koilwar)","सोन नदी (कोइलवर पुल)"),(1609.0,400,"Karmanasa River","कर्मनाशा नदी"),(1838.5,1000,"Yamuna River (Naini)","यमुना नदी (नैनी पुल)"),
 (2471.0,800,"Yamuna River (Delhi)","यमुना नदी (दिल्ली)"),
]

def mins(t):
    h,m = t.split(":"); return int(h)*60+int(m)

# absolute minutes from day1 00:00 for arrival/departure
out_h = []
for i,h in enumerate(halts):
    code,en,hi,km,arr,dep,day,pf,rj,size = h
    base=(day-1)*1440
    a = base+mins(arr) if arr else -1
    if dep:
        d = base+mins(dep)
        if a>=0 and d<a: d+=1440
    else: d=-1
    out_h.append((code,en,hi,spoken.get(code,hi),km,a,d,pf,rj,size))
# sanity
prev=-1
for h in out_h:
    for t in (h[5],h[6]):
        if t>=0: assert t>=prev,(h,prev); prev=t
rjk=[h[8] for h in out_h]
def real_km_from_rj(r):
    for i in range(len(rjk)-1):
        if rjk[i]<=r<=rjk[i+1]:
            f=(r-rjk[i])/(rjk[i+1]-rjk[i]); return i, f
    raise Exception(r)

def js(s): return '"'+s.replace('"','\\"')+'"'
L=[]
L.append("package com.playrang.trainsim;\n")
L.append("/** AUTO-GENERATED by tools/gen_route.py. Timetable of 14619 Tripura Sundari Express.\n * Halts/times/km/platforms: erail.in/train-enquiry/14619 (cross-checked confirmtkt.com/train-schedule/14619).\n * Non-stop stations, bridges: railjournal.in/Trains/14619 (positions mapped between neighbouring halts). */")
L.append("public final class RouteData {\n  private RouteData(){}")
L.append("  public static final String TRAIN_NO = \"14619\";")
L.append("  /** code, english, hindi(board), hindi(spoken) */")
L.append("  public static final String[][] HALT_NAMES = {")
for h in out_h: L.append("    {%s,%s,%s,%s},"%(js(h[0]),js(h[1]),js(h[2]),js(h[3])))
L.append("  };")
L.append("  /** km, arrival abs minutes from Day1 00:00 (-1 = origin), departure abs minutes (-1 = destination), platform, size(1 small..3 big) */")
L.append("  public static final int[][] HALT_DATA = {")
for h in out_h: L.append("    {%d,%d,%d,%d,%d},"%(h[4],h[5],h[6],h[7],h[9]))
L.append("  };")
L.append("  /** passing stations: section index (after halt i), fraction 0..1 within section */")
L.append("  public static final String[][] PASS_NAMES = {")
pd=[]
for r,c,en,hi in passing:
    i,f=real_km_from_rj(r); pd.append((i,f))
    L.append("    {%s,%s,%s},"%(js(c),js(en),js(hi)))
L.append("  };")
L.append("  public static final double[][] PASS_POS = {")
for i,f in pd: L.append("    {%d,%.4f},"%(i,f))
L.append("  };")
L.append("  /** bridges: section, fraction of centre, real length m */")
L.append("  public static final String[][] BRIDGE_NAMES = {")
bd=[]
for r,ln,en,hi in bridges:
    i,f=real_km_from_rj(r); bd.append((i,f,ln))
    L.append("    {%s,%s},"%(js(en),js(hi)))
L.append("  };")
L.append("  public static final double[][] BRIDGE_POS = {")
for i,f,ln in bd: L.append("    {%d,%.4f,%d},"%(i,f,ln))
L.append("  };")
L.append("}")
open("/workspace/work/train-game/repo/app/src/main/java/com/playrang/trainsim/RouteData.java","w").write("\n".join(L)+"\n")
print(len(out_h),"halts",len(passing),"passing",len(bridges),"bridges; total run min",out_h[-1][5]-out_h[0][6])
