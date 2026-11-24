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

package simbiotics.utils.maths;

import simbiotics.plugs.base.Exporter;

/**
 * Created by jonny on 30/01/17.
 */
public class DiffusionVerifier {

    /**
     * Solution is taken from [http://engineering.dartmouth.edu/~d30345d/courses/engs43/chapter2.pdf]
     * @param x
     * @param t
     * @return
     */
    public static double solve(double x, double t){
        double M = 100000; // substance amount
        double D = 1.0; // diffusion constant

       // return (M / Math.sqrt(4 * Math.PI * D * t)) * Math.exp(-(Math.pow(x, 2) / (4 * D * t)));
        return (M / Math.pow((4 * Math.PI * D * t), 1.5) * Math.exp(-(Math.pow(x, 2) / (4 * D * t))));
    }


    public static void main(String[] args){
        String results_directory = "/home/jonny/desktop/ideal_diffusion2/";
        //FileManager.createDirectory(results_directory);

        double dt = 0.01;
        //double dx = 1.5625;
        double dx = 0.78125;
        double t_max = 200;
        double x_max = 50;

        int i = 0;
        for(double t = dt; t <= t_max; t += dt){
            System.out.println("dir: " + results_directory);
            String file_name = "concentration_data_"+String.format( "%.3f", t);
            //String file_name = "concentration_data_"+(t);
            System.out.println("file: " + file_name);
            Exporter exporter = new Exporter(results_directory,  file_name);
            exporter.init(null);
           //exporter.print("distance");
            //exporter.println("conc");
            for(double x = 0; x <= x_max; x += dx){
                exporter.print(String.valueOf(x));
                exporter.println(String.valueOf(solve(x, t)));
            }
            exporter.finish();
        }

        // REMEMBER: paste -d , *.csv > output.csv
    }
}
