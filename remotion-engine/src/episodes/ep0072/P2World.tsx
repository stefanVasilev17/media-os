// Generated from SHA-pinned P2 v4 geometry. No invented timing or audio.
// Install only in an isolated EP0072 implementation; never replace the EP007 V1 source.
import React from 'react';
import {ATCameraRig} from '../../components/architectural-thinking/ATArchitecturePrimitives';

export function P2Definitions() {
  return (
    <defs>
      <radialGradient id={"worldGradient"} cx={"56%"} cy={"50%"} r={"78%"}>
        <stop stopColor={"#153b50"} />
        <stop offset={".42"} stopColor={"#0b2233"} />
        <stop offset={"1"} stopColor={"#050d17"} />
      </radialGradient>
      <radialGradient id={"vignette"}>
        <stop stopColor={"#06111d"} stopOpacity={"0"} />
        <stop offset={".72"} stopColor={"#050c16"} stopOpacity={"0"} />
        <stop offset={"1"} stopColor={"#02070e"} stopOpacity={".65"} />
      </radialGradient>
      <radialGradient id={"shadow"}>
        <stop stopColor={"#00060c"} stopOpacity={".85"} />
        <stop offset={"1"} stopColor={"#00060c"} stopOpacity={"0"} />
      </radialGradient>
      <radialGradient id={"pool"}>
        <stop stopColor={"#48c9de"} stopOpacity={".19"} />
        <stop offset={"1"} stopColor={"#48c9de"} stopOpacity={"0"} />
      </radialGradient>
      <linearGradient id={"floor"} x2={"0"} y2={"1"}>
        <stop stopColor={"#0b1e2d"} stopOpacity={"0"} />
        <stop offset={"1"} stopColor={"#0a1622"} stopOpacity={".85"} />
      </linearGradient>
      <linearGradient id={"card"} x1={"0"} y1={"0"} x2={"1"} y2={"1"}>
        <stop stopColor={"#397894"} />
        <stop offset={".18"} stopColor={"#1d5574"} />
        <stop offset={".57"} stopColor={"#123450"} />
        <stop offset={"1"} stopColor={"#0c223d"} />
      </linearGradient>
      <linearGradient id={"cardEdge"} x1={"0"} y1={"0"} x2={"1"} y2={"1"}>
        <stop stopColor={"#b5e6f4"} />
        <stop offset={".24"} stopColor={"#4ba9c0"} />
        <stop offset={".5"} stopColor={"#173f59"} />
        <stop offset={".9"} stopColor={"#72d2e6"} />
        <stop offset={"1"} stopColor={"#315770"} />
      </linearGradient>
      <linearGradient id={"metal"} x1={"0"} y1={"0"} x2={"1"} y2={"1"}>
        <stop stopColor={"#c6d9e2"} />
        <stop offset={".08"} stopColor={"#71899a"} />
        <stop offset={".21"} stopColor={"#293f50"} />
        <stop offset={".52"} stopColor={"#101e2b"} />
        <stop offset={".8"} stopColor={"#365060"} />
        <stop offset={".96"} stopColor={"#9fbac8"} />
        <stop offset={"1"} stopColor={"#263d4f"} />
      </linearGradient>
      <linearGradient id={"side"} x1={"0"} y1={"0"} x2={"1"} y2={"1"}>
        <stop stopColor={"#5e7486"} />
        <stop offset={".22"} stopColor={"#273c4d"} />
        <stop offset={".8"} stopColor={"#0a1622"} />
        <stop offset={"1"} stopColor={"#122536"} />
      </linearGradient>
      <linearGradient id={"face"} x1={"0"} y1={"0"} x2={"0"} y2={"1"}>
        <stop stopColor={"#33495a"} />
        <stop offset={".18"} stopColor={"#1b2c3a"} />
        <stop offset={"1"} stopColor={"#0c1826"} />
      </linearGradient>
      <linearGradient id={"display"} x1={"0"} y1={"0"} x2={"1"} y2={"1"}>
        <stop stopColor={"#173b50"} />
        <stop offset={".45"} stopColor={"#0d293c"} />
        <stop offset={"1"} stopColor={"#081c2c"} />
      </linearGradient>
      <linearGradient id={"approved"} x1={"0"} y1={"0"} x2={"1"} y2={"1"}>
        <stop stopColor={"#123c3b"} />
        <stop offset={"1"} stopColor={"#0b242c"} />
      </linearGradient>
      <linearGradient id={"gold"} x1={"0"} y1={"0"} x2={"1"} y2={"1"}>
        <stop stopColor={"#f9ebbb"} />
        <stop offset={".22"} stopColor={"#c3a56a"} />
        <stop offset={".45"} stopColor={"#e7ca8f"} />
        <stop offset={".78"} stopColor={"#937344"} />
        <stop offset={"1"} stopColor={"#e5c992"} />
      </linearGradient>
      <linearGradient id={"ceramic"} x1={"0"} y1={"0"} x2={"1"} y2={"0"}>
        <stop stopColor={"#577183"} />
        <stop offset={".12"} stopColor={"#b3cbd6"} />
        <stop offset={".37"} stopColor={"#e0e9ec"} />
        <stop offset={".68"} stopColor={"#b4c6ce"} />
        <stop offset={"1"} stopColor={"#586e7b"} />
      </linearGradient>
      <radialGradient id={"coffeeGradient"} cx={"38%"} cy={"30%"}>
        <stop stopColor={"#c59c70"} />
        <stop offset={".6"} stopColor={"#875d3d"} />
        <stop offset={"1"} stopColor={"#4c2b20"} />
      </radialGradient>
      <linearGradient id={"rackTop"} x1={"0"} y1={"0"} x2={"1"} y2={"1"}>
        <stop stopColor={"#7894a7"} />
        <stop offset={".18"} stopColor={"#405b70"} />
        <stop offset={"1"} stopColor={"#172e42"} />
      </linearGradient>
      <linearGradient id={"rackFace"} x1={"0"} y1={"0"} x2={"0"} y2={"1"}>
        <stop stopColor={"#526b7a"} />
        <stop offset={".12"} stopColor={"#304a5c"} />
        <stop offset={".5"} stopColor={"#1c3143"} />
        <stop offset={"1"} stopColor={"#0f2030"} />
      </linearGradient>
      <linearGradient id={"glass"} x1={"0"} y1={"0"} x2={"1"} y2={"1"}>
        <stop stopColor={"#93e4fa"} stopOpacity={".13"} />
        <stop offset={".4"} stopColor={"#4b9fbb"} stopOpacity={".025"} />
        <stop offset={"1"} stopColor={"#52b4d2"} stopOpacity={".11"} />
      </linearGradient>
      <linearGradient id={"keyMetal"} x1={"0"} y1={"0"} x2={"1"} y2={"1"}>
        <stop stopColor={"#d9edf3"} />
        <stop offset={".36"} stopColor={"#6c9bae"} />
        <stop offset={"1"} stopColor={"#305668"} />
      </linearGradient>
      <linearGradient id={"keyRed"} x1={"0"} y1={"0"} x2={"1"} y2={"1"}>
        <stop stopColor={"#f1b6a8"} />
        <stop offset={".4"} stopColor={"#e27c73"} />
        <stop offset={"1"} stopColor={"#8d3c42"} />
      </linearGradient>
      <filter id={"softGlow"} x={"-100%"} y={"-100%"} width={"300%"} height={"300%"}>
        <feGaussianBlur stdDeviation={"5"} result={"b"} />
        <feMerge>
          <feMergeNode in={"b"} />
          <feMergeNode in={"SourceGraphic"} />
        </feMerge>
      </filter>
      <filter id={"drop"} x={"-60%"} y={"-60%"} width={"220%"} height={"220%"}>
        <feDropShadow dx={"0"} dy={"18"} stdDeviation={"16"} floodColor={"#000712"} floodOpacity={".62"} />
      </filter>
      <filter id={"smallShadow"} x={"-40%"} y={"-40%"} width={"180%"} height={"180%"}>
        <feDropShadow dx={"0"} dy={"5"} stdDeviation={"4"} floodColor={"#00050b"} floodOpacity={".6"} />
      </filter>
    </defs>
  );
}

export function P2Environment() {
  return (<>
    <g id={"world"} transform={""} opacity={"1"}>
      <rect x={"0"} y={"0"} width={"1920"} height={"1080"} rx={"0"} fill={"url(#worldGradient)"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"0"} y={"520"} width={"1920"} height={"560"} rx={"0"} fill={"url(#floor)"} stroke={"none"} strokeWidth={"1"} />
      <path d={"M 965 505 L -1300 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L -1110 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L -920 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L -730 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L -540 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L -350 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L -160 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 30 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 220 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 410 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 600 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 790 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 980 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 1170 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 1360 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 1550 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 1740 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 1930 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 2120 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 2310 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 2500 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 2690 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 2880 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 3070 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 965 505 L 3260 1080"} stroke={"#537e94"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".095"} />
      <path d={"M 0 555 H 1920"} stroke={"#52798d"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".085"} />
      <path d={"M 0 585 H 1920"} stroke={"#52798d"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".085"} />
      <path d={"M 0 625 H 1920"} stroke={"#52798d"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".085"} />
      <path d={"M 0 677 H 1920"} stroke={"#52798d"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".085"} />
      <path d={"M 0 745 H 1920"} stroke={"#52798d"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".085"} />
      <path d={"M 0 835 H 1920"} stroke={"#52798d"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".085"} />
      <path d={"M 0 950 H 1920"} stroke={"#52798d"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".085"} />
      <path d={"M 0 1080 H 1920"} stroke={"#52798d"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".085"} />
      <rect x={"0"} y={"0"} width={"1920"} height={"1080"} rx={"0"} fill={"url(#vignette)"} stroke={"none"} strokeWidth={"1"} />
    </g>
    <ellipse cx={"268"} cy={"868"} rx={"240"} ry={"64"} fill={"url(#shadow)"} />
    <ellipse cx={"268"} cy={"863"} rx={"192.0"} ry={"44.8"} fill={"url(#pool)"} />
    <ellipse cx={"595"} cy={"914"} rx={"300"} ry={"75"} fill={"url(#shadow)"} />
    <ellipse cx={"595"} cy={"909"} rx={"240.0"} ry={"52.5"} fill={"url(#pool)"} />
    <ellipse cx={"1010"} cy={"900"} rx={"230"} ry={"78"} fill={"url(#shadow)"} />
    <ellipse cx={"1010"} cy={"895"} rx={"184.0"} ry={"54.599999999999994"} fill={"url(#pool)"} />
    <ellipse cx={"1610"} cy={"807"} rx={"250"} ry={"62"} fill={"url(#shadow)"} />
    <ellipse cx={"1610"} cy={"802"} rx={"200.0"} ry={"43.4"} fill={"url(#pool)"} />
  </>);
}

export function P2ContextPhone() {
  return (
    <g id={"banking-phone-context"} transform={"translate(140 179) scale(0.99)"} opacity={"1"}>
      <rect x={"0"} y={"0"} width={"315"} height={"650"} rx={"47"} fill={"url(#metal)"} stroke={"#a4c4d7"} strokeWidth={"1"} />
      <rect x={"5"} y={"5"} width={"305"} height={"640"} rx={"43"} fill={"#05111c"} stroke={"#90adbb"} strokeWidth={"0.9"} />
      <rect x={"13"} y={"13"} width={"289"} height={"624"} rx={"36"} fill={"url(#display)"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"-4"} y={"95"} width={"5"} height={"42"} rx={"2"} fill={"#90adbb"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"-4"} y={"164"} width={"5"} height={"55"} rx={"2"} fill={"#90adbb"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"-4"} y={"235"} width={"5"} height={"54"} rx={"2"} fill={"#90adbb"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"313"} y={"198"} width={"5"} height={"81"} rx={"2"} fill={"#7b9aa9"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"103"} y={"21"} width={"108"} height={"28"} rx={"14"} fill={"#03080e"} stroke={"none"} strokeWidth={"1"} />
      <circle cx={"197"} cy={"34"} r={"4"} fill={"#254351"} />
      <text x={"29"} y={"41"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"15"} fontWeight={"650"} fill={"#e6f0f3"} textAnchor={"start"}>{"9:41"}</text>
      <text x={"31"} y={"108"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"32"} fontWeight={"800"} fill={"#f1f7fa"} textAnchor={"start"}>{"nova."}</text>
      <circle cx={"266"} cy={"96"} r={"18"} fill={"#24445b"} stroke={"#6998ac"} />
      <text x={"266"} y={"102"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"16"} fontWeight={"600"} fill={"#e2eef2"} textAnchor={"middle"}>{"JD"}</text>
      <text x={"31"} y={"173"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"31"} fontWeight={"650"} fill={"#eef5f7"} textAnchor={"start"}>{"Your money."}</text>
      <text x={"31"} y={"211"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"31"} fontWeight={"650"} fill={"#eef5f7"} textAnchor={"start"}>{"Your control."}</text>
      <text x={"31"} y={"250"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"18"} fontWeight={"550"} fill={"#68d5e5"} textAnchor={"start"}>{"Personal banking"}</text>
      <rect x={"29"} y={"298"} width={"257"} height={"139"} rx={"17"} fill={"url(#card)"} stroke={"#43657a"} strokeWidth={"0.6"} />
      <text x={"48"} y={"330"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"20"} fontWeight={"600"} fill={"#e5eff4"} textAnchor={"start"}>{"Visa debit"}</text>
      <text x={"268"} y={"331"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"29"} fontWeight={"750"} fill={"#eef5f8"} textAnchor={"end"} fontStyle={"italic"}>{"VISA"}</text>
      <text x={"48"} y={"411"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"22"} fontWeight={"600"} fill={"#d9e8ed"} textAnchor={"start"}>{"•••• 8241"}</text>
      <rect x={"29"} y={"480"} width={"257"} height={"58"} rx={"14"} fill={"#65d6e4"} stroke={"none"} strokeWidth={"1"} />
      <text x={"157"} y={"517"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"22"} fontWeight={"700"} fill={"#102b3e"} textAnchor={"middle"}>{"Card details"}</text>
      <rect x={"105"} y={"617"} width={"104"} height={"4"} rx={"2"} fill={"#c0d8e3"} stroke={"none"} strokeWidth={"1"} />
    </g>
  );
}

export function P2Coffee() {
  return (
    <g id={"coffee"} transform={"translate(566 816) scale(0.66)"} opacity={"1"}>
      <ellipse cx={"108"} cy={"186"} rx={"134"} ry={"41"} fill={"#243b4b"} />
      <ellipse cx={"108"} cy={"180"} rx={"132"} ry={"39"} fill={"url(#ceramic)"} />
      <ellipse cx={"108"} cy={"180"} rx={"93"} ry={"26"} fill={"#8198a5"} />
      <ellipse cx={"108"} cy={"177"} rx={"73"} ry={"19"} fill={"#afc2cb"} />
      <path d={"M199 62 C260 39 273 121 213 143 L193 138"} stroke={"#728997"} strokeWidth={"23"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      <path d={"M201 62 C247 51 254 112 211 130"} stroke={"#dae4e7"} strokeWidth={"15"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      <path d={"M9 49 Q15 123 40 158 Q108 190 176 158 Q202 126 210 49 Z"} stroke={"#a4bac4"} strokeWidth={"1.2"} fill={"url(#ceramic)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      <ellipse cx={"110"} cy={"49"} rx={"102"} ry={"42"} fill={"#e3eaec"} />
      <ellipse cx={"110"} cy={"49"} rx={"91"} ry={"34"} fill={"url(#coffeeGradient)"} />
      <path d={"M112 70 Q112 49 108 29"} stroke={"#ecd6b6"} strokeWidth={"2.4"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      <path d={"M111 64 Q83 62 77 51 Q101 52 111 64 Q135 52 145 51 Q137 62 111 64"} stroke={"#e8caa6"} strokeWidth={"1.4"} fill={"#d8b48e"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".72"} />
      <path d={"M111 58 Q81 56 75 45 Q101 46 111 58 Q137 46 147 45 Q137 56 111 58"} stroke={"#e8caa6"} strokeWidth={"1.4"} fill={"#d8b48e"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".72"} />
      <path d={"M111 52 Q79 50 73 39 Q101 40 111 52 Q139 40 149 39 Q137 50 111 52"} stroke={"#e8caa6"} strokeWidth={"1.4"} fill={"#d8b48e"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".72"} />
      <path d={"M111 46 Q77 44 71 33 Q101 34 111 46 Q141 34 151 33 Q137 44 111 46"} stroke={"#e8caa6"} strokeWidth={"1.4"} fill={"#d8b48e"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".72"} />
      <path d={"M111 40 Q75 38 69 27 Q101 28 111 40 Q143 28 153 27 Q137 38 111 40"} stroke={"#e8caa6"} strokeWidth={"1.4"} fill={"#d8b48e"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".72"} />
    </g>
  );
}

export function P2VisaCard({progress}: {progress: number}) {
  return (
    <g id={"visa-card"} transform={`translate(${362 + 18 * progress} 481) scale(0.8) rotate(-10 254 160)`} opacity={"1"}>
      <rect x={"0"} y={"8"} width={"508"} height={"320"} rx={"26"} fill={"#071323"} stroke={"#426177"} strokeWidth={"1"} />
      <rect x={"0"} y={"0"} width={"508"} height={"320"} rx={"26"} fill={"url(#cardEdge)"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"2"} y={"2"} width={"504"} height={"316"} rx={"24"} fill={"url(#card)"} stroke={"none"} strokeWidth={"1"} />
      <clipPath id={"cardclip"}>
        <rect x={"3"} y={"3"} width={"502"} height={"314"} rx={"24"} />
      </clipPath>
      <g clipPath={"url(#cardclip)"}>
        <path d={"M -32 325 C 128 170, 280 344, 548 135"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.045"} />
        <path d={"M -32 330 C 128 175, 280 342, 548 139"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.047"} />
        <path d={"M -32 335 C 128 180, 280 340, 548 143"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.049"} />
        <path d={"M -32 340 C 128 185, 280 338, 548 147"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.051"} />
        <path d={"M -32 345 C 128 190, 280 336, 548 151"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.053"} />
        <path d={"M -32 350 C 128 195, 280 334, 548 155"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.055"} />
        <path d={"M -32 355 C 128 200, 280 332, 548 159"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.056999999999999995"} />
        <path d={"M -32 360 C 128 205, 280 330, 548 163"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.059"} />
        <path d={"M -32 365 C 128 210, 280 328, 548 167"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.061"} />
        <path d={"M -32 370 C 128 215, 280 326, 548 171"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.063"} />
        <path d={"M -32 375 C 128 220, 280 324, 548 175"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.065"} />
        <path d={"M -32 380 C 128 225, 280 322, 548 179"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.067"} />
        <path d={"M -32 385 C 128 230, 280 320, 548 183"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.069"} />
        <path d={"M -32 390 C 128 235, 280 318, 548 187"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.07100000000000001"} />
        <path d={"M -32 395 C 128 240, 280 316, 548 191"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.073"} />
        <path d={"M -32 400 C 128 245, 280 314, 548 195"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.075"} />
        <path d={"M -32 405 C 128 250, 280 312, 548 199"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.077"} />
        <path d={"M -32 410 C 128 255, 280 310, 548 203"} stroke={"#85c5dc"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.079"} />
        <path d={"M-25 210 C120 49 235 100 520 -33"} stroke={"#9edbec"} strokeWidth={"60"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".035"} />
      </g>
      <g id={"emv-chip"} transform={"translate(44 100) scale(1.05)"} opacity={"1"}>
        <rect x={"0"} y={"0"} width={"85"} height={"65"} rx={"10"} fill={"url(#gold)"} stroke={"#e9d8aa"} strokeWidth={"0.7"} />
        <path d={"M 0 20 H 27 L 35 13 H 50 L 59 20 H85 M0 45 H27 L35 52 H50 L59 45 H85 M27 20 V45 M59 20 V45 M35 13 V0 M50 13 V0 M35 52 V65 M50 52 V65"} stroke={"#7c653f"} strokeWidth={"1.3"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M3 9 Q3 3 12 3 H72"} stroke={"#fff4d3"} strokeWidth={"1.3"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".6"} />
      </g>
      <g transform={"translate(415 60) scale(0.75)"}>
        <path d={"M7.4399999999999995 -10.08 Q16.200000000000003 0 7.4399999999999995 10.08"} stroke={"#d7e9ef"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M13.64 -18.48 Q29.700000000000003 0 13.64 18.48"} stroke={"#d7e9ef"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M19.84 -26.88 Q43.2 0 19.84 26.88"} stroke={"#d7e9ef"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M26.04 -35.28 Q56.7 0 26.04 35.28"} stroke={"#d7e9ef"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      </g>
      <text x={"46"} y={"52"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"21"} fontWeight={"600"} fill={"#d7e8ef"} textAnchor={"start"}>{"nova. debit"}</text>
      <text x={"46"} y={"270"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"24"} fontWeight={"600"} fill={"#c7deea"} textAnchor={"start"}>{"•••• 8241"}</text>
      <text x={"465"} y={"270"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"65"} fontWeight={"800"} fill={"#f3f7fa"} textAnchor={"end"} fontStyle={"italic"} letterSpacing={"-3"}>{"VISA"}</text>
      <path d={"M18 45 V27 Q18 18 29 18 H477"} stroke={"#e1f4fa"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".32"} />
      <path d={"M17 290 Q17 311 35 311 H472 Q493 311 493 293"} stroke={"#79d9ee"} strokeWidth={"1.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".68"} filter={"url(#softGlow)"} />
    </g>
  );
}

export function P2TerminalReady() {
  return (
    <g id={"payment-terminal"} transform={"translate(880 354) scale(0.91) rotate(1 172 268)"} opacity={"1"}>
      <path d={"M50 12 L332 0 Q360 0 374 25 L410 485 Q413 513 388 530 L331 552 L26 537 Q7 528 6 501 L0 60 Q0 25 50 12Z"} stroke={"#283b4b"} strokeWidth={"2"} fill={"url(#side)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      <rect x={"0"} y={"0"} width={"344"} height={"536"} rx={"39"} fill={"url(#metal)"} stroke={"#89a4b4"} strokeWidth={"1.1"} />
      <rect x={"4"} y={"4"} width={"336"} height={"527"} rx={"35"} fill={"#0b1824"} stroke={"#405d71"} strokeWidth={"1.2"} />
      <rect x={"10"} y={"10"} width={"324"} height={"515"} rx={"30"} fill={"url(#face)"} stroke={"#6f8998"} strokeWidth={"0.8"} />
      <rect x={"21"} y={"27"} width={"302"} height={"335"} rx={"19"} fill={"#050d15"} stroke={"#4e6576"} strokeWidth={"1.5"} />
      <rect x={"28"} y={"34"} width={"288"} height={"321"} rx={"14"} fill={"url(#display)"} stroke={"none"} strokeWidth={"1"} />
      <path d={"M40 43 H300"} stroke={"#a3e5f0"} strokeWidth={"1.6"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".23"} />
      <text x={"47"} y={"76"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"20"} fontWeight={"600"} fill={"#9fbacb"} textAnchor={"start"} letterSpacing={"2"}>{"COFFEE"}</text>
      <text x={"47"} y={"137"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"55"} fontWeight={"650"} fill={"#f1f5f7"} textAnchor={"start"}>{"$4.50"}</text>
      <path d={"M48 154 H295"} stroke={"#587687"} strokeWidth={"1.2"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".5"} />
      <g transform={"translate(150 221) scale(1.15)"}>
        <path d={"M7.4399999999999995 -10.08 Q16.200000000000003 0 7.4399999999999995 10.08"} stroke={"#68d5e5"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M13.64 -18.48 Q29.700000000000003 0 13.64 18.48"} stroke={"#68d5e5"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M19.84 -26.88 Q43.2 0 19.84 26.88"} stroke={"#68d5e5"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M26.04 -35.28 Q56.7 0 26.04 35.28"} stroke={"#68d5e5"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      </g>
      <text x={"172"} y={"286"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"27"} fontWeight={"600"} fill={"#c9e6ef"} textAnchor={"middle"}>{"Tap card"}</text>
      <rect x={"29"} y={"382"} width={"286"} height={"102"} rx={"18"} fill={"#0d1b28"} stroke={"#314656"} strokeWidth={"1"} />
      <rect x={"43"} y={"399"} width={"78"} height={"59"} rx={"12"} fill={"#07131d"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"43"} y={"396"} width={"78"} height={"57"} rx={"12"} fill={"#7d3b46"} stroke={"#7c8e96"} strokeWidth={"0.6"} />
      <path d={"M51 402 H113"} stroke={"#d8e6ec"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".22"} />
      <text x={"82"} y={"434"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"28"} fontWeight={"650"} fill={"#edf4f6"} textAnchor={"middle"}>{"×"}</text>
      <rect x={"133"} y={"399"} width={"78"} height={"59"} rx={"12"} fill={"#07131d"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"133"} y={"396"} width={"78"} height={"57"} rx={"12"} fill={"#71603a"} stroke={"#7c8e96"} strokeWidth={"0.6"} />
      <path d={"M141 402 H203"} stroke={"#d8e6ec"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".22"} />
      <text x={"172"} y={"434"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"28"} fontWeight={"650"} fill={"#edf4f6"} textAnchor={"middle"}>{"‹"}</text>
      <rect x={"223"} y={"399"} width={"78"} height={"59"} rx={"12"} fill={"#07131d"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"223"} y={"396"} width={"78"} height={"57"} rx={"12"} fill={"#286c5d"} stroke={"#7c8e96"} strokeWidth={"0.6"} />
      <path d={"M231 402 H293"} stroke={"#d8e6ec"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".22"} />
      <text x={"262"} y={"434"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"28"} fontWeight={"650"} fill={"#edf4f6"} textAnchor={"middle"}>{"✓"}</text>
      <rect x={"122"} y={"503"} width={"100"} height={"9"} rx={"4"} fill={"#050b10"} stroke={"#536a7b"} strokeWidth={"0.6"} />
      <rect x={"130"} y={"16"} width={"84"} height={"5"} rx={"2.5"} fill={"#4c91a3"} stroke={"none"} strokeWidth={"1"} />
      <path d={"M20 50 V33 Q20 20 34 20 H305"} stroke={"#e7f2f6"} strokeWidth={"1.2"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".24"} />
    </g>
  );
}

export function P2TerminalProcessing() {
  return (
    <g id={"payment-terminal"} transform={"translate(880 354) scale(0.91) rotate(1 172 268)"} opacity={"1"}>
      <path d={"M50 12 L332 0 Q360 0 374 25 L410 485 Q413 513 388 530 L331 552 L26 537 Q7 528 6 501 L0 60 Q0 25 50 12Z"} stroke={"#283b4b"} strokeWidth={"2"} fill={"url(#side)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      <rect x={"0"} y={"0"} width={"344"} height={"536"} rx={"39"} fill={"url(#metal)"} stroke={"#89a4b4"} strokeWidth={"1.1"} />
      <rect x={"4"} y={"4"} width={"336"} height={"527"} rx={"35"} fill={"#0b1824"} stroke={"#405d71"} strokeWidth={"1.2"} />
      <rect x={"10"} y={"10"} width={"324"} height={"515"} rx={"30"} fill={"url(#face)"} stroke={"#6f8998"} strokeWidth={"0.8"} />
      <rect x={"21"} y={"27"} width={"302"} height={"335"} rx={"19"} fill={"#050d15"} stroke={"#4e6576"} strokeWidth={"1.5"} />
      <rect x={"28"} y={"34"} width={"288"} height={"321"} rx={"14"} fill={"url(#display)"} stroke={"none"} strokeWidth={"1"} />
      <path d={"M40 43 H300"} stroke={"#a3e5f0"} strokeWidth={"1.6"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".23"} />
      <text x={"47"} y={"76"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"20"} fontWeight={"600"} fill={"#9fbacb"} textAnchor={"start"} letterSpacing={"2"}>{"COFFEE"}</text>
      <text x={"47"} y={"137"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"55"} fontWeight={"650"} fill={"#f1f5f7"} textAnchor={"start"}>{"$4.50"}</text>
      <path d={"M48 154 H295"} stroke={"#587687"} strokeWidth={"1.2"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".5"} />
      <g transform={"translate(150 221) scale(1.15)"}>
        <path d={"M7.4399999999999995 -10.08 Q16.200000000000003 0 7.4399999999999995 10.08"} stroke={"#68d5e5"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M13.64 -18.48 Q29.700000000000003 0 13.64 18.48"} stroke={"#68d5e5"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M19.84 -26.88 Q43.2 0 19.84 26.88"} stroke={"#68d5e5"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M26.04 -35.28 Q56.7 0 26.04 35.28"} stroke={"#68d5e5"} strokeWidth={"3.8"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      </g>
      <text x={"172"} y={"286"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"27"} fontWeight={"600"} fill={"#c9e6ef"} textAnchor={"middle"}>{"Processing…"}</text>
      <rect x={"29"} y={"382"} width={"286"} height={"102"} rx={"18"} fill={"#0d1b28"} stroke={"#314656"} strokeWidth={"1"} />
      <rect x={"43"} y={"399"} width={"78"} height={"59"} rx={"12"} fill={"#07131d"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"43"} y={"396"} width={"78"} height={"57"} rx={"12"} fill={"#7d3b46"} stroke={"#7c8e96"} strokeWidth={"0.6"} />
      <path d={"M51 402 H113"} stroke={"#d8e6ec"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".22"} />
      <text x={"82"} y={"434"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"28"} fontWeight={"650"} fill={"#edf4f6"} textAnchor={"middle"}>{"×"}</text>
      <rect x={"133"} y={"399"} width={"78"} height={"59"} rx={"12"} fill={"#07131d"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"133"} y={"396"} width={"78"} height={"57"} rx={"12"} fill={"#71603a"} stroke={"#7c8e96"} strokeWidth={"0.6"} />
      <path d={"M141 402 H203"} stroke={"#d8e6ec"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".22"} />
      <text x={"172"} y={"434"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"28"} fontWeight={"650"} fill={"#edf4f6"} textAnchor={"middle"}>{"‹"}</text>
      <rect x={"223"} y={"399"} width={"78"} height={"59"} rx={"12"} fill={"#07131d"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"223"} y={"396"} width={"78"} height={"57"} rx={"12"} fill={"#286c5d"} stroke={"#7c8e96"} strokeWidth={"0.6"} />
      <path d={"M231 402 H293"} stroke={"#d8e6ec"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".22"} />
      <text x={"262"} y={"434"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"28"} fontWeight={"650"} fill={"#edf4f6"} textAnchor={"middle"}>{"✓"}</text>
      <rect x={"122"} y={"503"} width={"100"} height={"9"} rx={"4"} fill={"#050b10"} stroke={"#536a7b"} strokeWidth={"0.6"} />
      <rect x={"130"} y={"16"} width={"84"} height={"5"} rx={"2.5"} fill={"#4c91a3"} stroke={"none"} strokeWidth={"1"} />
      <path d={"M20 50 V33 Q20 20 34 20 H305"} stroke={"#e7f2f6"} strokeWidth={"1.2"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".24"} />
    </g>
  );
}

export function P2TerminalApproved() {
  return (
    <g id={"payment-terminal"} transform={"translate(880 354) scale(0.91) rotate(1 172 268)"} opacity={"1"}>
      <path d={"M50 12 L332 0 Q360 0 374 25 L410 485 Q413 513 388 530 L331 552 L26 537 Q7 528 6 501 L0 60 Q0 25 50 12Z"} stroke={"#283b4b"} strokeWidth={"2"} fill={"url(#side)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      <rect x={"0"} y={"0"} width={"344"} height={"536"} rx={"39"} fill={"url(#metal)"} stroke={"#89a4b4"} strokeWidth={"1.1"} />
      <rect x={"4"} y={"4"} width={"336"} height={"527"} rx={"35"} fill={"#0b1824"} stroke={"#405d71"} strokeWidth={"1.2"} />
      <rect x={"10"} y={"10"} width={"324"} height={"515"} rx={"30"} fill={"url(#face)"} stroke={"#6f8998"} strokeWidth={"0.8"} />
      <rect x={"21"} y={"27"} width={"302"} height={"335"} rx={"19"} fill={"#050d15"} stroke={"#4e6576"} strokeWidth={"1.5"} />
      <rect x={"28"} y={"34"} width={"288"} height={"321"} rx={"14"} fill={"url(#approved)"} stroke={"none"} strokeWidth={"1"} />
      <path d={"M40 43 H300"} stroke={"#a3e5f0"} strokeWidth={"1.6"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".23"} />
      <text x={"47"} y={"76"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"20"} fontWeight={"600"} fill={"#9fbacb"} textAnchor={"start"} letterSpacing={"2"}>{"COFFEE"}</text>
      <text x={"47"} y={"137"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"55"} fontWeight={"650"} fill={"#f1f5f7"} textAnchor={"start"}>{"$4.50"}</text>
      <path d={"M48 154 H295"} stroke={"#587687"} strokeWidth={"1.2"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".5"} />
      <circle cx={"172"} cy={"216"} r={"40"} fill={"#163d38"} stroke={"#76deb2"} strokeWidth={"3"} />
      <path d={"M152 216 L166 230 L192 204"} stroke={"#76deb2"} strokeWidth={"7"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      <text x={"172"} y={"291"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"31"} fontWeight={"750"} fill={"#76deb2"} textAnchor={"middle"}>{"APPROVED"}</text>
      <rect x={"29"} y={"382"} width={"286"} height={"102"} rx={"18"} fill={"#0d1b28"} stroke={"#314656"} strokeWidth={"1"} />
      <rect x={"43"} y={"399"} width={"78"} height={"59"} rx={"12"} fill={"#07131d"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"43"} y={"396"} width={"78"} height={"57"} rx={"12"} fill={"#7d3b46"} stroke={"#7c8e96"} strokeWidth={"0.6"} />
      <path d={"M51 402 H113"} stroke={"#d8e6ec"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".22"} />
      <text x={"82"} y={"434"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"28"} fontWeight={"650"} fill={"#edf4f6"} textAnchor={"middle"}>{"×"}</text>
      <rect x={"133"} y={"399"} width={"78"} height={"59"} rx={"12"} fill={"#07131d"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"133"} y={"396"} width={"78"} height={"57"} rx={"12"} fill={"#71603a"} stroke={"#7c8e96"} strokeWidth={"0.6"} />
      <path d={"M141 402 H203"} stroke={"#d8e6ec"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".22"} />
      <text x={"172"} y={"434"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"28"} fontWeight={"650"} fill={"#edf4f6"} textAnchor={"middle"}>{"‹"}</text>
      <rect x={"223"} y={"399"} width={"78"} height={"59"} rx={"12"} fill={"#07131d"} stroke={"none"} strokeWidth={"1"} />
      <rect x={"223"} y={"396"} width={"78"} height={"57"} rx={"12"} fill={"#286c5d"} stroke={"#7c8e96"} strokeWidth={"0.6"} />
      <path d={"M231 402 H293"} stroke={"#d8e6ec"} strokeWidth={"1"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".22"} />
      <text x={"262"} y={"434"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"28"} fontWeight={"650"} fill={"#edf4f6"} textAnchor={"middle"}>{"✓"}</text>
      <rect x={"122"} y={"503"} width={"100"} height={"9"} rx={"4"} fill={"#050b10"} stroke={"#536a7b"} strokeWidth={"0.6"} />
      <rect x={"130"} y={"16"} width={"84"} height={"5"} rx={"2.5"} fill={"#76deb2"} stroke={"none"} strokeWidth={"1"} />
      <path d={"M20 50 V33 Q20 20 34 20 H305"} stroke={"#e7f2f6"} strokeWidth={"1.2"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".24"} />
    </g>
  );
}

export function P2HypotheticalQualifier() {
  return (
    <g id={"hypothetical-qualifier"} transform={""} opacity={"1"}>
      <circle cx={"109"} cy={"91"} r={"4"} fill={"#e7b778"} />
      <text x={"125"} y={"99"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"21"} fontWeight={"550"} fill={"#c3ac8f"} textAnchor={"start"} letterSpacing={"2"}>{"HYPOTHETICAL SCENARIO"}</text>
    </g>
  );
}

export function P2ContactlessExchange() {
  return (
    <g id={"contactless-exchange"} transform={""} opacity={"1"}>
      <path d={"M784.0 577.5 Q809.0 603.5 784.0 629.5"} stroke={"#68d5e5"} strokeWidth={"2.5"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.72"} />
      <path d={"M810.0 569.0 Q838.0 604.0 810.0 639.0"} stroke={"#68d5e5"} strokeWidth={"2.5"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.5599999999999999"} />
      <path d={"M836.0 560.5 Q867.0 604.5 836.0 648.5"} stroke={"#68d5e5"} strokeWidth={"2.5"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={"0.39999999999999997"} />
    </g>
  );
}

export function P2RsaHeading() {
  return (<>
    <text x={"0"} y={"0"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"39"} fontWeight={"700"} fill={"#e6edf2"} textAnchor={"start"}>{"RSA"}</text>
    <circle cx={"111"} cy={"-12"} r={"5"} fill={"#ee8c88"} />
    <text x={"127"} y={"0"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"26"} fontWeight={"600"} fill={"#ee8c88"} textAnchor={"start"}>{"Compromised"}</text>
  </>);
}

export function P2RsaRecovery() {
  return (<>
    <g id={"key-public"} transform={"translate(0 42) scale(0.95)"} opacity={"1"}>
      <path d={"M24 46 A27 27 0 1 1 62 22 L140 22 L140 36 L124 36 L124 48 L108 48 L108 36 L64 36 A27 27 0 0 1 24 46 Z"} stroke={"#bad6e0"} strokeWidth={"1.5"} fill={"url(#keyMetal)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      <circle cx={"40"} cy={"23"} r={"9"} fill={"#122635"} stroke={"#bad6e0"} strokeWidth={"1"} />
    </g>
    <path d={"M147 66 H229"} stroke={"#ee8c88"} strokeWidth={"2.3"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} strokeDasharray={"5 8"} />
    <path d={"M219 58 L230 66 L219 74"} stroke={"#ee8c88"} strokeWidth={"2.3"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} />
    <g id={"key-private"} transform={"translate(250 42) scale(0.95)"} opacity={"1"}>
      <path d={"M24 46 A27 27 0 1 1 62 22 L140 22 L140 36 L124 36 L124 48 L108 48 L108 36 L64 36 A27 27 0 0 1 24 46 Z"} stroke={"#e3a9a0"} strokeWidth={"1.5"} fill={"url(#keyRed)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
      <circle cx={"40"} cy={"23"} r={"9"} fill={"#122635"} stroke={"#e3a9a0"} strokeWidth={"1"} />
    </g>
    <text x={"66"} y={"122"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"24"} fontWeight={"500"} fill={"#b4d0dd"} textAnchor={"middle"}>{"Public key"}</text>
    <text x={"317"} y={"122"} fontFamily={"Inter, Arial, sans-serif"} fontSize={"24"} fontWeight={"500"} fill={"#ee8c88"} textAnchor={"middle"}>{"Private key"}</text>
  </>);
}

export function P2DownstreamRack() {
  return (
    <g id={"payment-infrastructure-hint"} transform={"translate(1438 428) scale(0.97)"} opacity={"0.72"}>
      <rect x={"9"} y={"0"} width={"349"} height={"346"} rx={"26"} fill={"url(#glass)"} stroke={"#4e8ca4"} strokeWidth={"1.2"} />
      <g id={"server-1"} transform={""} opacity={"1"}>
        <path d={"M30 59 L67 33 H327 L290 59 Z"} stroke={"#7395a8"} strokeWidth={"1"} fill={"url(#rackTop)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M290 59 L327 33 V96 L290 122 Z"} stroke={"#4c6c80"} strokeWidth={"1"} fill={"url(#side)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <rect x={"30"} y={"59"} width={"260"} height={"63"} rx={"7"} fill={"url(#rackFace)"} stroke={"#7290a0"} strokeWidth={"1.1"} />
        <rect x={"38"} y={"66"} width={"15"} height={"49"} rx={"3"} fill={"url(#metal)"} stroke={"none"} strokeWidth={"1"} />
        <rect x={"268"} y={"66"} width={"15"} height={"49"} rx={"3"} fill={"url(#metal)"} stroke={"none"} strokeWidth={"1"} />
        <rect x={"59"} y={"69"} width={"165"} height={"43"} rx={"4"} fill={"#071522"} stroke={"none"} strokeWidth={"1"} />
        <circle cx={"65"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"74"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"80"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"86"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"92"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"98"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"104"} r={"2.05"} fill={"#395565"} />
        <rect x={"232"} y={"68"} width={"29"} height={"44"} rx={"4"} fill={"#102838"} stroke={"none"} strokeWidth={"1"} />
        <circle cx={"241"} cy={"81"} r={"3"} fill={"#68d5e5"} />
        <circle cx={"252"} cy={"81"} r={"3"} fill={"#4e8c99"} />
        <circle cx={"241"} cy={"96"} r={"3"} fill={"#76deb2"} />
        <circle cx={"252"} cy={"96"} r={"2"} fill={"#4a6674"} />
        <path d={"M59 63 H262"} stroke={"#c4e4ed"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".33"} />
      </g>
      <g id={"server-2"} transform={""} opacity={"1"}>
        <path d={"M30 141 L67 115 H327 L290 141 Z"} stroke={"#7395a8"} strokeWidth={"1"} fill={"url(#rackTop)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M290 141 L327 115 V178 L290 204 Z"} stroke={"#4c6c80"} strokeWidth={"1"} fill={"url(#side)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <rect x={"30"} y={"141"} width={"260"} height={"63"} rx={"7"} fill={"url(#rackFace)"} stroke={"#7290a0"} strokeWidth={"1.1"} />
        <rect x={"38"} y={"148"} width={"15"} height={"49"} rx={"3"} fill={"url(#metal)"} stroke={"none"} strokeWidth={"1"} />
        <rect x={"268"} y={"148"} width={"15"} height={"49"} rx={"3"} fill={"url(#metal)"} stroke={"none"} strokeWidth={"1"} />
        <rect x={"59"} y={"151"} width={"165"} height={"43"} rx={"4"} fill={"#071522"} stroke={"none"} strokeWidth={"1"} />
        <circle cx={"65"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"156"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"162"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"168"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"174"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"180"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"186"} r={"2.05"} fill={"#395565"} />
        <rect x={"232"} y={"150"} width={"29"} height={"44"} rx={"4"} fill={"#102838"} stroke={"none"} strokeWidth={"1"} />
        <circle cx={"241"} cy={"163"} r={"3"} fill={"#68d5e5"} />
        <circle cx={"252"} cy={"163"} r={"3"} fill={"#4e8c99"} />
        <circle cx={"241"} cy={"178"} r={"3"} fill={"#76deb2"} />
        <circle cx={"252"} cy={"178"} r={"2"} fill={"#4a6674"} />
        <path d={"M59 145 H262"} stroke={"#c4e4ed"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".33"} />
      </g>
      <g id={"server-3"} transform={""} opacity={"1"}>
        <path d={"M30 223 L67 197 H327 L290 223 Z"} stroke={"#7395a8"} strokeWidth={"1"} fill={"url(#rackTop)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <path d={"M290 223 L327 197 V260 L290 286 Z"} stroke={"#4c6c80"} strokeWidth={"1"} fill={"url(#side)"} strokeLinejoin={"round"} strokeLinecap={"round"} />
        <rect x={"30"} y={"223"} width={"260"} height={"63"} rx={"7"} fill={"url(#rackFace)"} stroke={"#7290a0"} strokeWidth={"1.1"} />
        <rect x={"38"} y={"230"} width={"15"} height={"49"} rx={"3"} fill={"url(#metal)"} stroke={"none"} strokeWidth={"1"} />
        <rect x={"268"} y={"230"} width={"15"} height={"49"} rx={"3"} fill={"url(#metal)"} stroke={"none"} strokeWidth={"1"} />
        <rect x={"59"} y={"233"} width={"165"} height={"43"} rx={"4"} fill={"#071522"} stroke={"none"} strokeWidth={"1"} />
        <circle cx={"65"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"238"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"244"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"250"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"256"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"262"} r={"2.05"} fill={"#395565"} />
        <circle cx={"65"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"71"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"77"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"83"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"89"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"95"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"101"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"107"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"113"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"119"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"125"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"131"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"137"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"143"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"149"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"155"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"161"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"167"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"173"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"179"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"185"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"191"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"197"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"203"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"209"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <circle cx={"215"} cy={"268"} r={"2.05"} fill={"#395565"} />
        <rect x={"232"} y={"232"} width={"29"} height={"44"} rx={"4"} fill={"#102838"} stroke={"none"} strokeWidth={"1"} />
        <circle cx={"241"} cy={"245"} r={"3"} fill={"#68d5e5"} />
        <circle cx={"252"} cy={"245"} r={"3"} fill={"#4e8c99"} />
        <circle cx={"241"} cy={"260"} r={"3"} fill={"#76deb2"} />
        <circle cx={"252"} cy={"260"} r={"2"} fill={"#4a6674"} />
        <path d={"M59 227 H262"} stroke={"#c4e4ed"} strokeWidth={"0.9"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".33"} />
      </g>
      <path d={"M24 37 V24 Q24 15 38 15 H332"} stroke={"#a7dcea"} strokeWidth={"1.7"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".5"} />
      <path d={"M24 306 V320 Q24 331 38 331 H331"} stroke={"#5bbad1"} strokeWidth={"1.7"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".45"} filter={"url(#softGlow)"} />
    </g>
  );
}

export function P2PosRoute() {
  return (<>
    <path d={"M1220 636 H1320 Q1340 636 1340 615 V607 Q1340 588 1362 588 H1438"} stroke={"#4a879c"} strokeWidth={"2.2"} fill={"none"} strokeLinejoin={"round"} strokeLinecap={"round"} opacity={".5"} />
    <rect x={"1431"} y={"578"} width={"15"} height={"20"} rx={"3"} fill={"#1c3e4e"} stroke={"#62bfd2"} strokeWidth={"1"} />
  </>);
}

export type P2VisualState = Readonly<{
  terminal: 'READY' | 'PROCESSING' | 'APPROVED';
  cardProgress: number;
  hypothetical: boolean;
  recovery: boolean;
  contactless: boolean;
  downstream: boolean;
}>;

// Optional presentation preserves the original state-only geometry for existing callers.
// The production adapter supplies cue-bound presentation derived from verified alignment.
export function P2World({state,presentation={coffeeOpacity:1,cameraY:0,cameraScale:1}}: {
  state: P2VisualState;
  presentation?: import('./p2Timing').P2Presentation;
}) {
  if (!Number.isFinite(presentation.coffeeOpacity) || presentation.coffeeOpacity < 0 || presentation.coffeeOpacity > 1 ||
      !Number.isFinite(presentation.cameraY) || presentation.cameraY < 0 || presentation.cameraY > 12 ||
      !Number.isFinite(presentation.cameraScale) || presentation.cameraScale < 1 || presentation.cameraScale > 1.035) {
    throw new Error('Invalid P2 presentation state');
  }
  if (!Number.isFinite(state.cardProgress) || state.cardProgress < 0 || state.cardProgress > 1 ||
      !['READY','PROCESSING','APPROVED'].includes(state.terminal) ||
      (state.recovery && !state.hypothetical) ||
      (state.terminal === 'APPROVED' && !state.recovery) ||
      (state.downstream && (state.terminal !== 'APPROVED' || !state.recovery))) {
    throw new Error('Invalid P2 semantic state');
  }
  return (
    <ATCameraRig x={0} y={presentation.cameraY} scale={presentation.cameraScale}>
      <svg width="1920" height="1080" viewBox="0 0 1920 1080" xmlns="http://www.w3.org/2000/svg">
        <P2Definitions />
        <P2Environment />
        <P2ContextPhone />
        <g opacity={presentation.coffeeOpacity}><P2Coffee /></g>
        <P2VisaCard progress={state.cardProgress} />
        {state.terminal === 'READY' ? <P2TerminalReady /> : state.terminal === 'PROCESSING' ? <P2TerminalProcessing /> : <P2TerminalApproved />}
        {state.hypothetical && <P2HypotheticalQualifier />}
        {state.hypothetical && <g id="rsa-hypothesis-model" transform="translate(788 159) scale(0.79)" opacity="1">
          <P2RsaHeading />
          {state.recovery && <P2RsaRecovery />}
        </g>}
        {state.contactless && <P2ContactlessExchange />}
        {state.downstream && <><P2DownstreamRack /><P2PosRoute /></>}
      </svg>
    </ATCameraRig>
  );
}
