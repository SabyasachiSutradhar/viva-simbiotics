package simbiotics.library.world;

import simbiotics.plugs.interfaces.iWorldTemplate;

/**
 * Created by jonny on 09/11/17.
 */
public class World2D implements iWorldTemplate {
    public double height = 100;
    public double width = 100;

    public World2D(){}
    public World2D(double height, double width){
        this.height = height;
        this.width = width;
    }

}
