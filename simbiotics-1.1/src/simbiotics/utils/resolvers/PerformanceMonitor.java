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

package simbiotics.utils.resolvers;

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.engine.Constants;
import simbiotics.core.model.World;
import simbiotics.utils.tools.Timer;

import java.util.ArrayList;

/**
 * Created by jonny on 28/10/15.
 */
public class PerformanceMonitor {
    public static ArrayList<Timer> timers = new ArrayList<>();

    /** Start a timer with the given timer id **/
    public static void startTimer(String timer_id){
        Timer timer = getTimer(timer_id);
        if(timer != null){
            timer.start_time = getCurrentTimeNano();
            return;
        }
        timer = new Timer(timer_id);
        timers.add(timer);
        timer.start_time = getCurrentTimeNano();
    }

    /** Stop a timer with the given timer id **/
    public static void stopTimer(String timer_id){
        for(Timer timer: timers){
            if(timer.timer_id.equals(timer_id)){
                timer.stop(getCurrentTimeNano());
                break;
            }
        }
    }

    /** Sum up all of the existing timers (nanos) **/
    public static long sumTimers(){
        long total = 0;
        for(Timer timer: timers) total += timer.getRunTimeNano();
        return total;
    }

    /** Get a timer object by its timer id **/
    public static Timer getTimer(String timer_id){
        for(Timer timer: timers) if(timer.timer_id.equals(timer_id)) return timer;
        return null;
    }

    /** Get the run time in nanos of a given timer (by its timer id) **/
    public static long getRunTimeNanoOf(String timer_id){
        return getTimer(timer_id).getRunTimeNano();
    }

    /** Get the run time in millis of a given timer (by its timer id) **/
    public static long getRunTimeMilliOf(String timer_id){
        Timer timer = getTimer(timer_id);
        if(timer != null)
            return getTimer(timer_id).getRunTimeMilli();
        else
            return 0;
    }

    /** Get the current system nano time **/
    public static long getCurrentTimeNano(){
        return System.nanoTime();
    }

    /** Print timers formatted **/
    public static void printTimers(int n){
        System.out.println(
                "Iteration: " + (n) + "\t Time: " + String.format( "%.2f", n * Constants.get("TIME_STEP")) + "\tParallelized: " + SimbioticsConfig.parallel
                        + "\nIteration time (milli): "  + PerformanceMonitor.getRunTimeMilliOf("iteration")
                        + "\n\tBiology time: "          + PerformanceMonitor.getRunTimeMilliOf("biology")
                        + "\n\tDiffusion time: "        + PerformanceMonitor.getRunTimeMilliOf("diffusion")
                        + "\n\tPhysics run time: "      + PerformanceMonitor.getRunTimeMilliOf("physics_run")
                        + "\n\tPhysics apply time: "    + PerformanceMonitor.getRunTimeMilliOf("physics_apply")
                        + "\n\tBalance time: "          + PerformanceMonitor.getRunTimeMilliOf("balance")
                        + "\n\tDraw time: "             + PerformanceMonitor.getRunTimeMilliOf("draw")
                        + "\n\tRemote changes time: "   + PerformanceMonitor.getRunTimeMilliOf("remote_changes")
                        + "\nTimers total time: "       + ((sumTimers() - PerformanceMonitor.getRunTimeNanoOf("iteration")) / 1000000)
                        + "\nPopulation: "              + World.getInstance().getPhysicalNodes().size()
        );
    }
}
