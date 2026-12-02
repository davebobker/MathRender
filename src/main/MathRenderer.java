package main;

public abstract class MathRenderer {
	public abstract MathBox exec(String command,Object[]args, RenderStyle render);
}
