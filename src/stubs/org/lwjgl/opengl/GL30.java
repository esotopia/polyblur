package org.lwjgl.opengl;
public class GL30 {
 public static int status=0x8CD5, bound;
 public static int glGenFramebuffers(){return 1;}
 public static void glBindFramebuffer(int target,int id){bound=id;}
 public static int glCheckFramebufferStatus(int target){return status;}
 public static void glFramebufferTexture2D(int target,int point,int type,int tex,int mip){}
}
