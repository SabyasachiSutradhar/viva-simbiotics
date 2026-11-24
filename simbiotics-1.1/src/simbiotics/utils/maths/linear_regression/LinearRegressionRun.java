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

package simbiotics.utils.maths.linear_regression;

import simbiotics.visualisation.renderer.cellparsers.iProcessor;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Scanner;

/**
 Created by jonny on 05/05/16. */
public class LinearRegressionRun {

    public static void main(String[] args) throws FileNotFoundException{

        int skip_lines = 1;
        //iProcessor x_parser = new ScaleParser(0.1);
        iProcessor x_parser = null;
        iProcessor y_parser = null;//new SquareRootDataParser();

        // create the scanner
        //Scanner scanner = new Scanner(new File("/home/jonny/waleed_hold/mon_23_may_wal_am/0_0_msd.csv"));
        //Scanner scanner = new Scanner(new File("/home/jonny/msd/waleeds_spec/msd_exporter2.csv"));
       // Scanner scanner = new Scanner(new File("/home/jonny/msd_exporter.csv"));
        //Scanner scanner = new Scanner(new File("/home/jonny/project/biofilm/results/msd.csv"));
        Scanner scanner = new Scanner(new File("/home/jonny/project/biofilm/results/msd.csv"));
        //Scanner scanner = new Scanner(new File("/home/jonny/project/results/msd.csv"));
        //Scanner scanner = new Scanner(new File("/home/jonny/msd/new_test_1/msd_exporter.csv"));
        scanner.useDelimiter(",");

        // skip lines
        for(int i = 0; i < skip_lines; i++)
            scanner.nextLine();

        // store raw values
        ArrayList<Double> values = new ArrayList<>();
        while(scanner.hasNext())
            values.add(Double.parseDouble(scanner.nextLine()));

        // parse values into x[] and y[] arrays
        double[] x = new double[values.size()];
        double[] y = new double[values.size()];
        for(int i = 0; i < x.length; i++){
            x[i] = x_parser == null ? i : (double)x_parser.parse(i);
            y[i] = y_parser == null ? values.get(i) : (double)y_parser.parse(values.get(i));
        }

        // run linear regression on the data
        LinearRegression linear_regression = new LinearRegression(x, y);

        // display information
        System.out.println("data size: " + values.size());
        System.out.println("msd gradient: " + linear_regression.slope());
        System.out.println("diffusion coefficient: " + linear_regression.slope() / 6);
        System.out.println();
        System.out.println("y[max] / m[max] (gradient): " + y[x.length-1] / x[y.length-1]);
        System.out.println("D = MSD / (6 * t) + C: " + (y[x.length-1] / (6 * x[y.length-1])));

        // close the scanner
        scanner.close();
    }


}
