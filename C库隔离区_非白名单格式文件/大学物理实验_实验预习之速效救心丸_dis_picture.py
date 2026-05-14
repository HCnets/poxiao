import time
picture="""
                                                           .                    
                                                            i                   
                               ;DEE########DDGLLt                               
                               ##################EEDD                           
            EjW           :####L##WLti;,:::::W###WWL#j     ,G     ;             
           f   j       # ####t#:j :::..    .:;fKtLLWW: , t.it                   
             #   ########  ##: G    ..,  t:   ,    .   #########  j             
            D  ##########K  .  f f  .                 ,##########L              
              ###   ; #####  G   #f   :   .;   i#    i##L#:D    ## ii           
             L##   #D :; ##  L  #    ;   , ,Ej#      ####  f#    ## .           
              D  ###G L  D#  E.     .    ,t    G:;  .f#i  ,  #D  D#             
                ###t;K L  #  f.f     t     #E:, :i.  D#  ::  ##:  E :           
              ###i   ; L. ,#i    t   ;   i  D,.      ## L     W##               
             ###t   .      Ei   G   .if;j .      ;   #D D      ##G              
            K###  :    ; E#  i G   , ;    : ..:jj    f,  G     f###fG           
           ##W,E ;    ;          #G        ##D i        f      iK####:          
     :    #####Wt;;;: .   ,      .EiGG..:.: :      j#########EKGK####.          
         ##W####K######W##EW :i  i .#    :K  :    tEE#W####EE#EfD#####  :       
     DK  : K ,  #    ,       ##K D  ,. :  tf, ,    #: if   tD  :G:WWf###        
     K  j     ;G             t##E  ::#E   ;  ,,   j  ,:   .   t   L:   ##       
    #; ####  K W               #### . .    .#.t####f                   . LWi    
   W# .#E### E  E               K#Wt if   i i K####D                      K     
   #f  #t#D##  #           i     W##t;W,   f  .##KW#i                     K#L   
   ##  #LKKW i K ;DEW            :#f L#    iE  #####   #W#j       .       ##;   
   ### ####  E:K###W###E:fL:,.:  ##  .i : K DE f### ,###KEKWKWK#WW####WWW##,    
   j##Wf #t iKK,K#K        W##WKE#W :.   G# ;#W: f  ,GED       t:jKKK#KKDG#:    
     EL        j         DL     ,i   W,.,     j:,    :        :,,.   ;  ;K#;    
     Wi        :D   .  ;G . . :    f#  ;.,D   ,     ..       .jDG;.  ,,jE#WW    
     KW,   K#WW###WD#.f   ;i j ;#f   i.:  .EG,EL#E#   :   ,K;.,fDji,:EDLfE##,   
     #G.:..EKGtGEDf,:K   f#    :#;f  #D ..j.   ,K ,  , . :L::::jEi;::DfiGE##:   
   iE#GLfDLKKWKEDLG .f#EE  :DGG;  .KE.., f. . i,.EWti: : Ljt;,:;i,:. ,,;EW##j   
   f#WGj     ..   .i:#D  i f    f,E  #f.: ,Gj:LKE:   Kt  ..     ......:jGW###.  
   LWEL.    .. iLG::E t  ##        , ::,,i t.    .. :                 ..tDW##,  
   DWKD.   ; j;E    tt  ,EEj t   :G  iG  :: .f ; . j                 ..:tfK##i  
  .###j:  G:     ,:i  f:iLt##  t, ,, jK.    ,   : j                   ..,tK##G. 
  ;K##i  .ii , L: j   # E  Ki    ;L  Di       ;; ,,  ;.                .,tE##K: 
  f##D,      #     L t   Gi    i; :. ,i      : i.                       tjE###t 
  L##E;      :.     f :f:  ,  ,,  j .  ..L.                            .ttK###i 
  j##G,      j    .. ,               :;     .                         :.fDKW##i 
  ;##D:     . ,   ,  f               ..                                ,jGE###i 
  t##i       : #D   :                 ,.                              i.tDK###t 
  f##;.      . :.i                 , :;                             :..,fWK###i 
  K##i.    #,    ;i  :  .      ,:    tt                         f : D..,fK###Wt 
  K##;.    #W, . : i ;  i      ; ,   :    .                     , j K;.:,KW##K; 
  .##i:    ## :,: : t , ;  i:.       .     .                     D L#i  .EK##f. 
   ##i:    f#   i,   i    .:.        :                           , ##,  ;L###i  
   K#j:     # i   t ;      ..,                                  .  ##  ,,G###i  
   D#;,     WGt   t    ;  :;:: .                                :  #G  ,,K###f  
   G##D:     #L:     ;i  :    ;                                   ##.   jW###,  
   G###i.    ##      ,   .                                       .#t   ,DW###.  
   G###K      # .       :   : ,                                  ##    ,iW##E   
   f###Kt ::  fi         :, ,                                    ##   .,j###j   
    t##E,,; ,  ##    .  :                                      ### ,.,tW###D    
     ###Gtf    L#;  G    iD                               ;   .#GW   LG####j    
     ####WW; .   ##    ft                                    ###W    WW###D     
     #####KL.    ##G                                        f#Dj :, iW####i     
      f##j:,i     .##i   ,                               .#WK#K    ,G####ff     
       ##,;i,,:    j###  ..   .:           :;            ##,GD     fE####L.     
      i f##;K;:  .   ####t   ,j, :   .::,:  .if      ;:##W##; ;   tE#####.      
       E.##EKE,. ,;  .#####   ;t             .      ;###WW#  .t ..LW####K       
        it###KD;:  D   ;#####ED                 :WE###W##      ..jK####,L       
         GE###WD;       .#######Ki,          ,i########G        ifW###Lt,       
          ,####EDLfiii     ######################W###         .jG######         
         f ######Lji   .     itW################W#K.          ,E#####K,         
           ;;####WKLi::     .    fE;::;ijE#:tfj ,        . :,GD####EDi          
           i ######EL,.       .                      ;     iGK######E           
             . E####W;:;  : .  . ;;    .:.:    ,   ,.    fLW######D             
             .  #####it,:,G .jj  . . :    : ,  .:  .   .jDt######f              
              : LE#####KL::,    : .                  ;tK#W######i               
               t; i######KW.;if  . .                :EK########  .              
                 ,t j######KDGEiL;t;i....  .... :ti;:########;                  
                 .i# ########WEKKfGftLt;;,;tt;iLjLELK######L                    
                    i  #########W#WWKEEEDGDEEEDKD########.   .                  
                     f j#####WLL##########W#W##Dt######D..  ,                   
                       ,Eij##########################,: ,                       
                         j WfjD#####################f  ;                        
                            L  iW################f: .                           
                             :K,:;W##tE#####D,f,;                               
                                         ,                                      
                                                           .                 

"""
def display_picture():
   picture1 = ' '.join(picture)
   lines = picture1.splitlines()
   step=20
   # 延迟输出字符串
   for i in range(0,len(lines),step):
       chunk = '\n'.join(lines[i:i + step])
       print(chunk)
       time.sleep(1) 
   print()  # 输出完成后换行
