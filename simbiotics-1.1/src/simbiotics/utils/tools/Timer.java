/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.utils.tools;

/**
 * Created by jonny on 28/10/15.
 */

public class Timer {
    public String timer_id;
    public long start_time, stop_time;
    public boolean running;

    public Timer(String timer_id){
        this(timer_id, 0);
    }
    public Timer(String timer_id, long start_time){
        this.timer_id = timer_id;
        this.start_time = start_time;
        this.stop_time = 0;
        this.running = true;
    }

    public void stop(long stop_time){
        this.running = false;
        this.stop_time = stop_time;
    }

    public long getRunTimeNano(){
        return stop_time - start_time;
    }

    public long getRunTimeMilli(){
        return (stop_time - start_time) / 1000000;
    }
}