package simbiotics.library.models.igem;

import cx3dp.utilities.Matrix;

/**
 * Created by jonny on 12/10/17.
 */
public class Area {
    public double[] position = new double[3];
    public double[] dimensions = new double[3];

    public Area(){

    }
    public Area(double[] position, double[] dimensions){
        this.position = position;
        this.dimensions = dimensions;
    }

    public double[] getMins(){
        return Matrix.add(position, Matrix.scalarMult(-0.5, dimensions));
    }

    public double[] getMaxs(){
        return Matrix.add(position, Matrix.scalarMult(0.5, dimensions));
    }

    public Area getCopy(){
        return new Area(position.clone(), dimensions.clone());
    }
}