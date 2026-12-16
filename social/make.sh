#!/bin/bash
# Composes the 4:5 social video from the two raw recordings and the card PNGs.
set -euo pipefail
cd "$(dirname "$0")"
FF=${FFMPEG:-/opt/homebrew/bin/ffmpeg}; X=(-c:v libx264 -preset slow -crf 16 -pix_fmt yuv420p -r 30)
CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
for s in title light medium heavy result end; do "$CHROME" --headless=new --disable-gpu --hide-scrollbars --default-background-color=00000000 --window-size=1080,1350 --virtual-time-budget=5000 --screenshot=$s.png "file://$PWD/card.html#$s" 2>/dev/null; done
al(){ "$FF" -v error -y -ss $2 -i "$1" -vf "fps=30,tpad=stop_mode=clone:stop_duration=8,scale=432:960:flags=lanczos" -t 27 -an "${X[@]}" $3; }
al ../recordings/argent-cloud-full.mp4 2.05 a.mp4; al ../recordings/callstack-device-cloud-full.mp4 2.6 b.mp4
seg(){ "$FF" -v error -y -f lavfi -i "color=white:s=1080x1350:r=30:d=$3" -ss $2 -t $3 -i a.mp4 -ss $2 -t $3 -i b.mp4 -loop 1 -t $3 -i $1.png -filter_complex "[0][1]overlay=84:330[x];[x][2]overlay=564:330[y];[y][3]overlay=0:0,format=yuv420p[o]" -map "[o]" -t $3 "${X[@]}" s_$1.mp4; }
seg light 3.0 4.2; seg medium 10.0 4.2; seg heavy 17.3 5.2; seg result 23.6 3.2
card(){ "$FF" -v error -y -loop 1 -t $2 -i $1.png -f lavfi -i "color=white:s=1080x1350:r=30:d=$2" -filter_complex "[1][0]overlay=0:0,format=yuv420p[o]" -map "[o]" -t $2 "${X[@]}" s_$1.mp4; }
card title 2.6; card end 4.5
"$FF" -v error -y -i s_title.mp4 -i s_light.mp4 -i s_medium.mp4 -i s_heavy.mp4 -i s_result.mp4 -i s_end.mp4 -filter_complex "[0][1]xfade=transition=fade:duration=0.4:offset=2.2[v1];[v1][2]xfade=transition=fade:duration=0.4:offset=6.0[v2];[v2][3]xfade=transition=fade:duration=0.4:offset=9.8[v3];[v3][4]xfade=transition=fade:duration=0.4:offset=14.6[v4];[v4][5]xfade=transition=fade:duration=0.4:offset=17.4,format=yuv420p[o]" -map "[o]" -c:v libx264 -preset slow -crf 19 -r 30 -movflags +faststart ../argent-cloud-vs-callstack-social.mp4
rm -f a.mp4 b.mp4 s_*.mp4
