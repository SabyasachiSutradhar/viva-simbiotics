package simbiotics.library.links.triggers.actions;

import simbiotics.library.links.triggers.base.Action;

import java.awt.*;

/**
 * Created by jonny on 30/01/18.
 */
public class aChangeColour extends Action {

    public int r = 0;
    public int g = 0;
    public int b = 0;
    public int a = 0;

    public aChangeColour(){
        super("change_colour");
    }

    public aChangeColour(int r, int g, int b, int a){
        this();
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
    }

    @Override
    public void execute(){
        agent.setColor(new Color(r, g, b, a));
    }

    @Override
    public Action getCopy(){
        aChangeColour changer = new aChangeColour(r, g, b, a);
        changer.action_id = action_id;
        return changer;
    }
}
