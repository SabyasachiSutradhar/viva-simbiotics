package simbiotics.library.links.triggers.actions;

import simbiotics.library.links.triggers.base.Action;

import java.awt.*;

/**
 * Created by jonny on 30/01/18.
 */
public class aKillCell extends Action {


    public aKillCell(){
        super("kill_cell");
    }

    @Override
    public void execute(){
        agent.kill();
    }

    @Override
    public Action getCopy(){
        return new aKillCell();
    }
}
