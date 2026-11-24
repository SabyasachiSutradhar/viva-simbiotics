#!/bin/bash

resolution=xdpyinfo | grep dimensions | sed -r 's/^[^0-9]*([0-9]+x[0-9]+).*$/\1/'

Xaxis=$(xrandr --current | grep '*' | uniq | awk '{print $1}' | cut -d 'x' -f1)
Yaxis=$(xrandr --current | grep '*' | uniq | awk '{print $1}' | cut -d 'x' -f2)

croppedXaxis=$(($Xaxis))
croppedYaxis=$(($Yaxis-100))
python easybiotics/qSimbiotics.py --size=$croppedXaxis"x"$croppedYaxis
