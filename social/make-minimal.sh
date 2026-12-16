#!/bin/bash
# Minimal cut: one continuous real-time shot of both recordings, medium into heavy stage.
set -euo pipefail
cd "$(dirname "$0")"
FF=${FFMPEG:-/opt/homebrew/bin/ffmpeg}; START=11.0; DUR=12
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --disable-gpu --hide-scrollbars --default-background-color=00000000 --window-size=1080,1350 --virtual-time-budget=5000 --screenshot=minimal.png "file://$PWD/minimal.html" 2>/dev/null
V="fps=30,tpad=stop_mode=clone:stop_duration=8,scale=432:960:flags=lanczos,trim=start=$START:duration=$DUR,setpts=PTS-STARTPTS"
"$FF" -v error -y -f lavfi -i "color=black:s=1080x1350:r=30:d=$DUR" -ss 2.05 -i ../recordings/argent-cloud-full.mp4 -ss 2.6 -i ../recordings/callstack-device-cloud-full.mp4 -loop 1 -t $DUR -i minimal.png \
 -filter_complex "[1:v]$V[a];[2:v]$V[b];[0][a]overlay=84:290[x];[x][b]overlay=564:290[y];[y][3]overlay=0:0,fade=in:st=0:d=0.3,fade=out:st=$(echo "$DUR-0.3"|bc):d=0.3,format=yuv420p[o]" \
 -map "[o]" -t $DUR -c:v libx264 -preset slow -crf 18 -r 30 -movflags +faststart ../argent-cloud-vs-callstack-minimal.mp4
