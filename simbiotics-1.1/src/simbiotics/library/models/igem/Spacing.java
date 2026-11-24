package simbiotics.library.models.igem;

/**
 * Created by jonny on 12/10/17.
 */
public class Spacing {
    public double[] intervals = new double[3];

    public Spacing(){}
    public Spacing(double[] intervals){
        this.intervals = intervals;
    }

    public Spacing getCopy(){
        return new Spacing(intervals.clone());
    }
}
