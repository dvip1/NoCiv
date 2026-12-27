#version 330
in vec2 v_uv;
uniform sampler2D u_props;
void main() {
    if (texture(u_props, v_uv).a < 0.45) discard;
}
