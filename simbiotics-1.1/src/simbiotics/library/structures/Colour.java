package simbiotics.library.structures;

import java.awt.*;

/**
 * Created by jonny on 18/11/17.
 */
public class Colour {
    public int r = 0;
    public int g = 0;
    public int b = 0;
    public int a = 255;
    private Color color = null;

    public Colour(){}
    public Colour(int r, int g, int b, int a){
        setR(r);
        setG(g);
        setB(b);
        setA(a);
    }

    public Color getColorObject(){
        if(color == null)
            color = new Color(r, g, b, a);
        return color;
    }
    public int getR(){
        return r;
    }

    public void setR(int r){
        this.r = r;
    }

    public int getG(){
        return g;
    }

    public void setG(int g){
        this.g = g;
    }

    public int getB(){
        return b;
    }

    public void setB(int b){
        this.b = b;
    }

    public int getA(){
        return a;
    }

    public void setA(int a){
        this.a = a;
    }
}
