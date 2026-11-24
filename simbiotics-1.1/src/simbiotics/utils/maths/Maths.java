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

import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Pair;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import cx3dp.utilities.Matrix;
import simbiotics.library.structures.Position;

import static cx3dp.utilities.Matrix.dot;
import static cx3dp.utilities.Matrix.norm;

/**
 * Created by jonny on 12/09/15.
 */
public class Maths {

    private static double randomAngle;

    /** Returns the log2 of given value **/
    public static int log2(int bits) {
        if(bits == 0) return 0;
        return 31 - Integer.numberOfLeadingZeros(bits);
    }

    /** Get a random unit vector **/
    public static double[] randomUnitVector() {
        double theta = Math.random() * (Math.PI * 2);
        double z = -1 + (Math.random() * 2);

        return new double[]{
                Math.sqrt(1 - Math.pow(z, 2)) * Math.cos(theta),
                Math.sqrt(1 - Math.pow(z, 2)) * Math.sin(theta),
                z
        };
    }

    /** Get a random unit vector **/
    public static double[] randomUnitVector2D(Axis axis_a, Axis axis_b){
        double theta = Math.random() * (Math.PI * 2);
        double z = -1 + (Math.random() * 2);

        double[] unit_vector = new double[]{0.0, 0.0, 0.0};
        unit_vector[axis_a.ordinal()] = Math.sqrt(1 - Math.pow(z, 2)) * Math.cos(theta);
        unit_vector[axis_b.ordinal()] = Math.sqrt(1 - Math.pow(z, 2)) * Math.sin(theta);

        return unit_vector;
    }

    /** Get a povray in 3D space within the given max_range **/
    public static double[] get3DPosition(double range) {
        return new double[]{
                -range + ((2 * range) * World.getRandomDouble()),
                -range + ((2 * range) * World.getRandomDouble()),
                -range + ((2 * range) * World.getRandomDouble())
        };
    }

    /** Get a povray in 3D space within the given max_range **/
    public static double[] get3DPosition(double[] bounds){
        return new double[]{
                -bounds[0] + ((2 * bounds[0]) * World.getRandomDouble()),
                -bounds[1] + ((2 * bounds[1]) * World.getRandomDouble()),
                -bounds[2] + ((2 * bounds[2]) * World.getRandomDouble())
        };
    }
    public static double[] get3DPosition(double[] bounds, double margin){
        return new double[]{
                -bounds[0] + margin + (((2 * (bounds[0]- margin))) * World.getRandomDouble()),
                -bounds[1] + margin + (((2 * (bounds[1]- margin))) * World.getRandomDouble()),
                -bounds[2] + margin + (((2 * (bounds[2]- margin))) * World.getRandomDouble())
        };
    }

    public static double[] negativeMatrix(double[] force){
        return new double[]{
                -force[0],
                -force[1],
                -force[2]
        };
    }

    protected static double[] getMin(double[] a, double[] b){
        double[] temp = new double[3];
        temp[0] = Math.min(a[0], b[0]);
        temp[1] = Math.min(a[1], b[1]);
        temp[2] = Math.min(a[2], b[2]);
        return temp;
    }


    protected static double[] getMax(double[] a, double[] b){
        double[] temp = new double[3];
        temp[0] = Math.max(a[0], b[0]);
        temp[1] = Math.max(a[1], b[1]);
        temp[2] = Math.max(a[2], b[2]);
        return temp;
    }

    /**
     * Sample from a gamma distribution. See:
     * http://vyshemirsky.blogspot.com/2007/11/sample-from-gamma-distribution-in-java.html
     */
    public static synchronized double sampleGamma(double k, double theta) {
        boolean accept = false;
        if (k < 1) {
            // Weibull algorithm
            double c = (1 / k);
            double d = ((1 - k) * Math.pow(k, (k / (1 - k))));
            double u, v, z, e, x;
            do {
                u = World.getRandomDouble();
                v = World.getRandomDouble();
                z = -Math.log(u);
                e = -Math.log(v);
                x = Math.pow(z, c);
                if ((z + e) >= (d + x)) {
                    accept = true;
                }
            } while (!accept);
            return (x * theta);
        } else {
            // Cheng's algorithm
            double b = (k - Math.log(4));
            double c = (k + Math.sqrt(2 * k - 1));
            double lam = Math.sqrt(2 * k - 1);
            double cheng = (1 + Math.log(4.5));
            double u, v, x, y, z, r;
            do {
                u = World.getRandomDouble();
                v = World.getRandomDouble();
                y = ((1 / lam) * Math.log(v / (1 - v)));
                x = (k * Math.exp(y));
                z = (u * v * v);
                r = (b + (c * y) - x);
                if ((r >= ((4.5 * z) - cheng)) ||
                        (r >= Math.log(z))) {
                    accept = true;
                }
            } while (!accept);
            return (x * theta);
        }
    }

    public static double[] generateRandomPositionInCircle(Pair<Axis, Double> plane, double radius){
        //Pick two random numbers in the max_range (0, 1), namely a and b. If b < a, swap them. Your point is (b*R*cos(2*pi*a/b), b*R*sin(2*pi*a/b)).
        double a = Math.random();
        double b = Math.random();

        if(b < a){
            double temp = a;
            a = b;
            b = temp;
        }

        double point_a = (b * radius * Math.cos(2 * Math.PI * (a / b)));
        double point_b = (b * radius * Math.sin(2 * Math.PI * (a / b)));
        double[] position = {0.0, 0.0, 0.0};

        int n = 0;
        for(int i = 0; i < 3; i++){
            if(i == plane.getKey().ordinal())
                position[i] = plane.getValue();
            else
                position[i] = n++ == 0 ? point_a : point_b;
        }

        return position;
    }

    public static double angleBetween(double[] a, double[] b){
        return Math.acos(dot(a, b) / (norm(a) * norm(b)));
    }

    public static double volumeOfSphere(double radius){
        return (4 / 3) * Math.PI * radius * radius * radius;
    }

    public static double radiusOfSphere(double volume){
        return Math.cbrt(volume * 1.90985932) / 2;
    }

    public static boolean areEquivalent(double[] c1, double[] c2){
        boolean equivalent = true;
        for(int i = 0; i < c1.length; i++)
            equivalent &= c1[i] == c2[i];
        return equivalent;
    }

    public static double[] generateEmpty3DVector(){
        return new double[]{0.0, 0.0, 0.0};
    }

    public static double[] randomForce(double variation){
        return new double[]{-variation + (2 * Math.random() * variation), -variation + (2 * Math.random() * variation), -variation + (2 * Math.random() * variation)};
    }

    public static double getRandomAngle(double variation){
        return 3.14 * Matrix.norm(randomForce(variation)) * Constants.get("TIME_STEP");
    }

    public static double[] centerBetween(double[] position1, double[] position2){
        double[] line = World.getInstance().getShortestVectorBetween(position2, position1);
        double distance = Matrix.norm(line);
        double[] direction = Matrix.normalize(line);
        return Matrix.add(position1, Matrix.scalarMult(distance/2, direction));
    }

    public static double distanceBetween(double[] position1, double[] position2){
        return Matrix.norm(World.getInstance().getShortestVectorBetween(position1, position2));
    }

    public static double[] add(double[] position, Position local_position){
        double[] new_position = new double[3];
        new_position[0] = position[0] + local_position.getX();
        new_position[1] = position[1] + local_position.getY();
        new_position[2] = position[2] + local_position.getZ();
        return new_position;
    }

    /** Randomly deviate a value by a variation factor (0 - 1) **/
    public static double deviate(double value, double variation){
        return value - (value * variation) + (2 * value * variation * Math.random());
    }

    /** Randomly deviate a value by a given value **/
    public static double deviateByValue(double value, double variation){
        return value - (variation) + (2 *  variation * Math.random());
    }

    /** Randomly deviate a value by a variation **/
    public static double deviatePositively(double value, double variation){
        return value + (value * variation * Math.random());
    }

    public static double[] offsetPosition(double[] position, double variation){
        return new double[]{deviateByValue(position[0], variation), deviateByValue(position[1], variation), deviateByValue(position[2], variation)};
    }

    public static boolean isNumeric(String str){
        try{
            double d = Double.parseDouble(str);
        }catch(NumberFormatException nfe){
            return false;
        }
        return true;
    }

    public static double getVolumeOfCapsule(double length, double radius){
        // πr2((4/3)r + a)
        return Math.PI * Math.pow(radius, 2) * (((4/3) * radius) + length);
    }
}
